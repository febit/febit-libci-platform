/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.apache.commons.lang3.ArrayUtils;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.febit.lang.util.Maps;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.console.model.audit.data.SpaceCreatedData;
import org.febit.libci.platform.console.model.audit.data.SpaceDeletedData;
import org.febit.libci.platform.console.model.audit.data.SpaceMovedData;
import org.febit.libci.platform.console.model.audit.data.SpacePathChangedData;
import org.febit.libci.platform.console.model.audit.data.SpaceUpdatedData;
import org.febit.libci.platform.console.model.audit.data.SpaceVisibilityChangedData;
import org.febit.libci.platform.console.model.projectspace.*;
import org.febit.libci.platform.console.repository.dao.ProjectDao;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceDao;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.console.util.ProjectPaths;
import org.febit.libci.platform.jmodel.po.ProjectSpacePO;

import org.jspecify.annotations.Nullable;

import java.util.*;

import static org.febit.lang.util.Defaults.nvl;

@lombok.extern.slf4j.Slf4j
@Repository
@lombok.RequiredArgsConstructor
public class ProjectSpaceRepo {

    public static final long ROOT_SPACE_ID = 0L;
    private final AppAuth auth;
    private final ProjectSpaceDao dao;
    private final ProjectDao projectDao;
    private final Audits audits;

    private static Long[] append(Long[] base, Long id) {
        return ArrayUtils.add(base, id);
    }

    public static Long normalizeParentId(@Nullable Long parentId) {
        return nvl(parentId, ROOT_SPACE_ID);
    }

    public ProjectSpacePO require(Long id) {
        return requireActive(id);
    }

    @Nullable
    public ProjectSpacePO findByFullPath(String fullPath) {
        return dao.findByFullPath(fullPath);
    }

    public Page<ProjectSpacePO> search(Pagination page, ProjectSpaceFilter form) {
        return dao.page(page, form);
    }

    public Page<ProjectSpacePO> search(Pagination page, ProjectSpaceAdminFilter form) {
        return dao.page(page, form);
    }

    public List<ProjectSpacePO> list(ProjectSpaceFilter form) {
        return dao.listBy(form);
    }

    public List<ProjectSpacePO> list(ProjectSpaceAdminFilter form) {
        return dao.listBy(form);
    }

    public List<ProjectSpacePO> listSubtree(Long rootId) {
        var all = subtreeByParentGraph(rootId);
        var byId = Maps.mapping(all, ProjectSpacePO::getId);
        var root = byId.get(rootId);
        if (root == null) {
            return List.of();
        }
        var parentId = root.getParentId();
        if (parentId != ROOT_SPACE_ID && dao.findById(parentId) == null) {
            return List.of();
        }
        var childrenByParent = Maps.grouping(all, ProjectSpacePO::getParentId);
        var subtree = new ArrayList<ProjectSpacePO>();
        collectSubtree(rootId, byId, childrenByParent, subtree);
        return subtree;
    }

    private List<ProjectSpacePO> subtreeByParentGraph(Long rootId) {
        var root = dao.findById(rootId);
        if (root == null) {
            return List.of();
        }
        var result = new ArrayList<ProjectSpacePO>();
        result.add(root);
        var frontier = List.of(rootId);
        while (!frontier.isEmpty()) {
            var children = dao.listByParentIds(frontier);
            result.addAll(children);
            frontier = children.stream().map(ProjectSpacePO::getId).toList();
        }
        return result;
    }

    public long countBy(ProjectSpaceFilter form) {
        return dao.countBy(form);
    }

    @Transactional(rollbackFor = Exception.class)
    public ProjectSpacePO create(ProjectSpaceCreateForm form) {
        var parentId = normalizeParentId(form.getParentId());
        String parentFull;
        Long[] parentIds;
        if (parentId == ROOT_SPACE_ID) {
            parentFull = "";
            parentIds = new Long[0];
        } else {
            var parent = requireActive(parentId);
            parentFull = parent.getFullPath();
            parentIds = parent.getParentIds();
        }
        assertPathAbsent(parentId, form.getPath(), null);
        var po = new ProjectSpacePO();
        po.setName(form.getName());
        po.setPath(form.getPath());
        po.setVisibility(nvl(form.getVisibility(), Visibility.PRIVATE));
        po.setParentId(parentId);
        po.setDescription(nvl(form.getDescription(), ""));
        po.setAvatarRevision(0);
        po.created(auth);
        po.setFullPath(ProjectPaths.fullPath(parentFull, form.getPath()));
        dao.insert(po);
        var nodeParentIds = parentIds.length == 0 ? new Long[]{po.getId()} : append(parentIds, po.getId());
        po.setParentIds(nodeParentIds);
        dao.updateParentIds(po.getId(), nodeParentIds, auth);
        audits.publish(SpaceCreatedData.builder()
                .name(po.getName())
                .visibility(po.getVisibility())
                .toEvent(ObjectRef.of(po))
        );
        return po;
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, ProjectSpaceUpdateForm form) {
        var po = requireActive(id);
        dao.updateBase(id, form.getName(), form.getDescription(), auth);
        audits.publish(SpaceUpdatedData.builder()
                .name(nvl(form.getName(), po.getName()))
                .toEvent(ObjectRef.of(po))
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void patchPath(Long id, String path) {
        var po = requireActive(id);
        var from = po.getFullPath();
        assertPathAbsent(po.getParentId(), path, id);
        dao.updatePath(id, path, auth);
        var subtree = recomputeSubtreePaths(id);
        audits.publish(SpacePathChangedData.builder()
                .name(po.getName())
                .from(from)
                .to(subtree.isEmpty() ? po.getFullPath() : subtree.getFirst().getFullPath())
                .toEvent(ObjectRef.of(po))
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void patchVisibility(Long id, Visibility visibility) {
        var po = requireActive(id);
        var from = po.getVisibility();
        dao.updateVisibility(id, visibility, auth);
        audits.publish(SpaceVisibilityChangedData.builder()
                .name(po.getName())
                .from(from)
                .to(visibility)
                .toEvent(ObjectRef.of(po))
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void move(Long id, ProjectSpaceMoveForm form) {
        var po = requireActive(id);
        var from = po.getFullPath();
        var newParentId = normalizeParentId(form.getParentId());
        if (newParentId != ROOT_SPACE_ID) {
            ConsoleErrors.CONSOLE_PROJECT_SPACE_NOT_FOUND.whenFalse(
                    !Objects.equals(newParentId, id),
                    "Project-space cannot be its own parent: {0}", id
            );
            requireActive(newParentId);
            var subtree = collectSubtreeIds(id);
            ConsoleErrors.CONSOLE_PROJECT_SPACE_CYCLE_DETECTED.whenFalse(
                    !subtree.contains(newParentId),
                    "Move would form a cycle: {0} -> {1}", id, newParentId
            );
        }
        dao.updateParentId(id, newParentId, auth);
        var subtree = recomputeSubtreePaths(id);
        audits.publish(SpaceMovedData.builder()
                .name(po.getName())
                .from(from)
                .to(subtree.isEmpty() ? po.getFullPath() : subtree.getFirst().getFullPath())
                .toEvent(ObjectRef.of(po))
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Long id) {
        var po = requireActive(id);
        var subtreeIds = collectSubtreeIds(id);
        var projectCount = projectDao.countBySpace(subtreeIds);
        ConsoleErrors.CONSOLE_PROJECT_SPACE_NOT_EMPTY.whenFalse(
                projectCount == 0,
                "Project-space subtree contains projects: {0}", id
        );
        ConsoleErrors.CONSOLE_PROJECT_SPACE_NOT_EMPTY.whenFalse(
                subtreeIds.size() == 1,
                "Project-space not empty: {0}", id
        );
        dao.deleteById(id, auth);
        audits.publish(SpaceDeletedData.builder()
                .name(po.getName())
                .toEvent(ObjectRef.of(po))
        );
    }

    private void assertPathAbsent(Long parentId, String path, @Nullable Long exceptId) {
        ConsoleErrors.CONSOLE_NAME_CONFLICT.whenFalse(
                !dao.existsByParentIdAndPath(parentId, path, exceptId),
                "Project-space path conflict: {0}", path
        );
    }

    private ProjectSpacePO requireActive(Long id) {
        var po = dao.findById(id);
        ConsoleErrors.CONSOLE_PROJECT_SPACE_NOT_FOUND.whenNull(po, "Project-space not found: {0}", id);
        assert po != null;
        return po;
    }

    private Set<Long> collectSubtreeIds(Long rootId) {
        var root = dao.findById(rootId);
        if (root == null) {
            return Set.of();
        }
        return new HashSet<>(dao.listSubtreeIds(root.getFullPath()));
    }

    private void collectSubtree(
            Long id,
            Map<Long, ProjectSpacePO> byId,
            Map<Long, List<ProjectSpacePO>> childrenByParent,
            List<ProjectSpacePO> subtree
    ) {
        var po = byId.get(id);
        if (po == null) {
            return;
        }
        subtree.add(po);
        for (var child : childrenByParent.getOrDefault(id, List.of())) {
            collectSubtree(child.getId(), byId, childrenByParent, subtree);
        }
    }

    private List<ProjectSpacePO> recomputeSubtreePaths(Long rootId) {
        var all = subtreeByParentGraph(rootId);
        var byId = Maps.mapping(all, ProjectSpacePO::getId);
        var childrenByParent = Maps.grouping(all, ProjectSpacePO::getParentId);
        var root = byId.get(rootId);
        if (root == null) {
            return List.of();
        }
        var parentId = root.getParentId();
        var parent = parentId == ROOT_SPACE_ID ? null : dao.findById(parentId);
        if (parent == null && parentId != ROOT_SPACE_ID) {
            // Parent space is soft-deleted: skip this round instead of overwriting the whole subtree with a wrong path
            // prefix.
            log.warn("[Repo] Space path recompute skipped: parent missing id={} parentId={}", rootId, parentId);
            return List.of();
        }
        String parentFull = parent == null ? "" : parent.getFullPath();
        Long[] parentIds = parent == null || parent.getParentIds() == null
                ? new Long[0]
                : parent.getParentIds();
        var subtree = new ArrayList<ProjectSpacePO>();
        recomputeNode(rootId, parentFull, parentIds, byId, childrenByParent, subtree);
        return subtree;
    }

    private void recomputeNode(
            Long id,
            String parentFull,
            Long[] parentIds,
            Map<Long, ProjectSpacePO> byId,
            Map<Long, List<ProjectSpacePO>> childrenByParent,
            List<ProjectSpacePO> subtree
    ) {
        var po = byId.get(id);
        if (po == null) {
            return;
        }
        String fullPath = ProjectPaths.fullPath(parentFull, po.getPath());
        Long[] nodeParentIds = parentIds.length == 0 ? new Long[]{id} : append(parentIds, id);
        if (!Objects.equals(fullPath, po.getFullPath())
                || !Arrays.deepEquals(nodeParentIds, po.getParentIds())) {
            po.setFullPath(fullPath);
            po.setParentIds(nodeParentIds);
            dao.updateStructure(po.getId(), fullPath, nodeParentIds, auth);
        }
        subtree.add(po);
        for (var child : childrenByParent.getOrDefault(id, List.of())) {
            recomputeNode(child.getId(), fullPath, nodeParentIds, byId, childrenByParent, subtree);
        }
    }
}
