/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.febit.lang.util.Maps;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.audit.SysAuditDataBuilder;
import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.console.model.activity.data.ProjectArchivedData;
import org.febit.libci.platform.console.model.activity.data.ProjectCreatedData;
import org.febit.libci.platform.console.model.activity.data.ProjectDeletedData;
import org.febit.libci.platform.console.model.activity.data.ProjectPathChangedData;
import org.febit.libci.platform.console.model.activity.data.ProjectUnarchivedData;
import org.febit.libci.platform.console.model.activity.data.ProjectUpdatedData;
import org.febit.libci.platform.console.model.activity.data.ProjectVisibilityChangedData;
import org.febit.libci.platform.console.model.project.*;
import org.febit.libci.platform.console.repository.dao.ProjectDao;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceDao;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.console.util.ProjectPaths;
import org.febit.libci.platform.jmodel.po.ProjectPO;
import org.febit.libci.platform.jmodel.po.ProjectSpacePO;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

import static org.febit.lang.util.Defaults.nvl;

@Repository
@lombok.RequiredArgsConstructor
public class ProjectRepo {

    private final AppAuth auth;
    private final ProjectDao dao;
    private final ProjectSpaceDao spaceDao;
    private final Activities activities;
    private final Audits audits;

    private void audit(ProjectPO po, SysAuditDataBuilder builder) {
        audits.publish(builder.toEvent(ObjectRef.of(po)));
    }

    private static Long rootSpaceIdOf(ProjectSpacePO space) {
        var parentIds = space.getParentIds();
        return parentIds == null || parentIds.length == 0 ? space.getId() : parentIds[0];
    }

    public ProjectPO require(Long id) {
        return requireActive(id);
    }

    @Nullable
    public ProjectPO findByFullPath(String fullPath) {
        return dao.findByFullPath(fullPath);
    }

    public Page<ProjectPO> search(Pagination page, ProjectFilter form) {
        return dao.page(page, form);
    }

    public Page<ProjectPO> search(Pagination page, ProjectAdminFilter form) {
        return dao.page(page, form);
    }

    public List<ProjectPO> list(ProjectFilter form) {
        return dao.listBy(form);
    }

    public long countBy(ProjectFilter form) {
        return dao.countBy(form);
    }

    @Transactional(rollbackFor = Exception.class)
    public ProjectPO create(Long spaceId, ProjectCreateForm form) {
        var space = requireSpace(spaceId);
        assertPathAbsent(spaceId, form.getPath(), null);
        var po = new ProjectPO();
        po.setName(form.getName());
        po.setPath(form.getPath());
        po.setVisibility(nvl(form.getVisibility(), Visibility.PRIVATE));
        po.setDescription(nvl(form.getDescription(), ""));
        po.setArchived(false);
        po.setAvatarRevision(0);
        po.setSpaceId(spaceId);
        po.setRootSpaceId(rootSpaceIdOf(space));
        po.setFullPath(ProjectPaths.fullPath(space.getFullPath(), form.getPath()));
        po.created(auth);
        dao.insert(po);
        activities.publish(ProjectCreatedData.builder()
                .name(po.getName())
                .visibility(po.getVisibility())
                .toEvent(po.getId(), ObjectRef.of(po))
        );
        return po;
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, ProjectUpdateForm form) {
        var po = requireActive(id);
        dao.updateBase(id, form.getName(), form.getDescription(), auth);
        activities.publish(ProjectUpdatedData.builder()
                .name(form.getName())
                .toEvent(id, ObjectRef.of(po))
        );
        audit(po, org.febit.libci.platform.console.model.audit.data.ProjectUpdatedData.builder()
                .name(form.getName())
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void patchPath(Long id, String path) {
        var po = requireActive(id);
        var space = requireSpace(po.getSpaceId());
        assertPathAbsent(po.getSpaceId(), path, id);
        var from = po.getPath();
        dao.updatePath(id, path, ProjectPaths.fullPath(space.getFullPath(), path), auth);
        activities.publish(ProjectPathChangedData.builder()
                .from(from)
                .to(path)
                .toEvent(id, ObjectRef.of(po))
        );
        audit(po, org.febit.libci.platform.console.model.audit.data.ProjectPathChangedData.builder()
                .name(po.getName())
                .from(from)
                .to(path)
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void patchVisibility(Long id, Visibility visibility) {
        var po = requireActive(id);
        var from = po.getVisibility();
        dao.updateVisibility(id, visibility, auth);
        activities.publish(ProjectVisibilityChangedData.builder()
                .from(from)
                .to(visibility)
                .toEvent(id, ObjectRef.of(po))
        );
        audit(po, org.febit.libci.platform.console.model.audit.data.ProjectVisibilityChangedData.builder()
                .name(po.getName())
                .from(from)
                .to(visibility)
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void patchArchived(Long id, boolean archived) {
        var po = requireActive(id);
        var updated = dao.updateArchived(id, archived, auth);
        ConsoleErrors.CONSOLE_PROJECT_STATE_CONFLICT.whenFalse(updated > 0, "Project state conflict: {0}", id);
        activities.publish(archived
                ? ProjectArchivedData.builder()
                .toEvent(id, ObjectRef.of(po))
                : ProjectUnarchivedData.builder()
                .toEvent(id, ObjectRef.of(po))
        );
        audit(po, archived
                ? org.febit.libci.platform.console.model.audit.data.ProjectArchivedData.builder()
                        .name(po.getName())
                : org.febit.libci.platform.console.model.audit.data.ProjectUnarchivedData.builder()
                        .name(po.getName())
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void syncRootSpaceIds(List<ProjectSpacePO> spaces) {
        if (spaces.isEmpty()) {
            return;
        }
        var rootSpaceId = rootSpaceIdOf(spaces.getFirst());
        var spaceIds = spaces.stream().map(ProjectSpacePO::getId).toList();
        dao.updateRootSpaceIdBySpaceIds(spaceIds, rootSpaceId, auth);
    }

    @Transactional(rollbackFor = Exception.class)
    public void recomputeFullPaths(List<ProjectSpacePO> spaces) {
        if (spaces.isEmpty()) {
            return;
        }
        var fullPathBySpaceId = Maps.mapping(
                spaces,
                ProjectSpacePO::getId,
                ProjectSpacePO::getFullPath
        );
        for (var po : dao.listActiveBySpaceIds(fullPathBySpaceId.keySet())) {
            var spaceFull = fullPathBySpaceId.get(po.getSpaceId());
            var fullPath = ProjectPaths.fullPath(spaceFull, po.getPath());
            if (!Objects.equals(fullPath, po.getFullPath())) {
                dao.updateFullPath(po.getId(), fullPath, auth);
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Long id) {
        var po = requireActive(id);
        dao.deleteById(po.getId(), auth);
        activities.publish(ProjectDeletedData.builder()
                .toEvent(id, ObjectRef.of(po))
        );
        audit(po, org.febit.libci.platform.console.model.audit.data.ProjectDeletedData.builder()
                .name(po.getName())
                .path(po.getPath())
        );
    }

    public void requireNotArchived(@Nullable Long id) {
        var po = id == null ? null : dao.findById(id);
        ConsoleErrors.CONSOLE_PROJECT_NOT_FOUND.whenNull(po, "Project not found: {0}", id);
        assert po != null;
        ConsoleErrors.CONSOLE_PROJECT_ARCHIVED.whenFalse(!po.getArchived(), "Project archived: {0}", id);
    }

    public void requireArchived(@Nullable Long id) {
        var po = id == null ? null : dao.findById(id);
        ConsoleErrors.CONSOLE_PROJECT_NOT_FOUND.whenNull(po, "Project not found: {0}", id);
        assert po != null;
        ConsoleErrors.CONSOLE_PROJECT_STATE_CONFLICT.whenFalse(po.getArchived(), "Project not archived: {0}", id);
    }

    private ProjectPO requireActive(Long id) {
        var po = dao.findById(id);
        ConsoleErrors.CONSOLE_PROJECT_NOT_FOUND.whenNull(po, "Project not found: {0}", id);
        assert po != null;
        return po;
    }

    private ProjectSpacePO requireSpace(Long id) {
        var po = spaceDao.findById(id);
        ConsoleErrors.CONSOLE_PROJECT_SPACE_NOT_FOUND.whenNull(po, "Project-space not found: {0}", id);
        assert po != null;
        return po;
    }

    private void assertPathAbsent(Long spaceId, String path, @Nullable Long exceptId) {
        ConsoleErrors.CONSOLE_NAME_CONFLICT.whenFalse(
                !dao.existsBySpaceIdAndPath(spaceId, path, exceptId),
                "Project path conflict: {0}", path
        );
    }
}
