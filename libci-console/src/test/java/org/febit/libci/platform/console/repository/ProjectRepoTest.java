/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.common.jooq.SearchForm;
import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;
import org.febit.libci.platform.common.domain.activity.ProjectActivityType;
import org.febit.libci.platform.common.domain.audit.SysAuditEvent;
import org.febit.libci.platform.common.domain.audit.SysAuditType;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.console.model.activity.data.ProjectArchivedData;
import org.febit.libci.platform.console.model.activity.data.ProjectCreatedData;
import org.febit.libci.platform.console.model.activity.data.ProjectDeletedData;
import org.febit.libci.platform.console.model.activity.data.ProjectPathChangedData;
import org.febit.libci.platform.console.model.activity.data.ProjectUnarchivedData;
import org.febit.libci.platform.console.model.activity.data.ProjectUpdatedData;
import org.febit.libci.platform.console.model.activity.data.ProjectVisibilityChangedData;
import org.febit.libci.platform.console.model.project.ProjectCreateForm;
import org.febit.libci.platform.console.model.project.ProjectFilter;
import org.febit.libci.platform.console.model.project.ProjectUpdateForm;
import org.febit.libci.platform.console.repository.dao.ProjectDao;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceDao;
import org.febit.libci.platform.jmodel.po.ProjectPO;
import org.febit.libci.platform.jmodel.po.ProjectSpacePO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.febit.libci.platform.test.support.BusinessExceptionAssertions.assertBusinessFailure;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectRepoTest {

    private static final long SPACE_ID = 3L;

    @Mock
    private AppAuth auth;
    @Mock
    private ProjectDao dao;
    @Mock
    private ProjectSpaceDao spaceDao;
    @Mock
    private Activities activities;
    @Mock
    private Audits audits;

    @InjectMocks
    private ProjectRepo repo;

    private static ProjectSpacePO space(long id, String fullPath) {
        var po = new ProjectSpacePO();
        po.setId(id);
        po.setFullPath(fullPath);
        po.setParentIds(new Long[]{id});
        return po;
    }

    private static ProjectPO project(long id, String path) {
        var po = new ProjectPO();
        po.setId(id);
        po.setName("project-" + id);
        po.setSpaceId(SPACE_ID);
        po.setPath(path);
        po.setAvatarRevision(0);
        return po;
    }

    private static ProjectCreateForm form(String path) {
        var form = new ProjectCreateForm();
        form.setName(path);
        form.setPath(path);
        form.setOwnerSelf(false);
        return form;
    }

    private ProjectActivityEvent captureActivity() {
        var captor = forClass(ProjectActivityEvent.Builder.class);
        verify(activities).publish(captor.capture());
        return captor.getValue().build();
    }

    private SysAuditEvent captureAudit() {
        var captor = forClass(SysAuditEvent.Builder.class);
        verify(audits).publish(captor.capture());
        return captor.getValue().build();
    }

    @Test
    void createRejectsPathTakenByAnotherProjectInSpace() {
        when(spaceDao.findById(SPACE_ID)).thenReturn(space(SPACE_ID, "group"));
        when(dao.existsBySpaceIdAndPath(SPACE_ID, "backend", null)).thenReturn(true);

        assertThatThrownBy(() -> repo.create(SPACE_ID, form("backend")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Project path conflict");

        verify(dao, never()).insert(any(ProjectPO.class));
    }

    @Test
    void patchPathRejectsPathTakenByAnotherProject() {
        when(dao.findById(11L)).thenReturn(project(11L, "backend"));
        when(spaceDao.findById(SPACE_ID)).thenReturn(space(SPACE_ID, "group"));
        when(dao.existsBySpaceIdAndPath(SPACE_ID, "taken", 11L)).thenReturn(true);

        assertThatThrownBy(() -> repo.patchPath(11L, "taken"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Project path conflict");

        verify(dao, never()).updatePath(any(), any(), any(), any());
    }

    @Test
    void patchPathAllowsKeepingOwnPath() {
        when(dao.findById(11L)).thenReturn(project(11L, "backend"));
        when(spaceDao.findById(SPACE_ID)).thenReturn(space(SPACE_ID, "group"));
        when(dao.existsBySpaceIdAndPath(SPACE_ID, "backend", 11L)).thenReturn(false);

        repo.patchPath(11L, "backend");

        verify(dao).updatePath(eq(11L), eq("backend"), eq("group/backend"), any());
    }

    @Test
    void requireThrowsWhenTheProjectIsMissing() {
        when(dao.findById(9L)).thenReturn(null);

        assertThatThrownBy(() -> repo.require(9L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void findByFullPathPassesTheNullableResultThrough() {
        when(dao.findByFullPath("group/backend")).thenReturn(null);

        assertThat(repo.findByFullPath("group/backend")).isNull();
    }

    @Test
    void searchReturnsProjectPos() {
        when(dao.page(any(Pagination.class), any(SearchForm.class)))
                .thenReturn(Page.of(1, 20, 1, List.of(project(11L, "backend"))));

        var page = repo.search(Pagination.of(1, 20), new ProjectFilter());

        assertThat(page.getRows()).hasSize(1);
        assertThat(page.getRows().getFirst()).isInstanceOf(ProjectPO.class);
    }

    @Test
    void listReturnsProjectPos() {
        when(dao.listBy(any(SearchForm.class))).thenReturn(List.of(project(11L, "backend")));

        assertThat(repo.list(new ProjectFilter())).hasSize(1)
                .allSatisfy(po -> assertThat(po).isInstanceOf(ProjectPO.class));
    }

    @Test
    void countByPassesThrough() {
        when(dao.countBy(any(ProjectFilter.class))).thenReturn(4L);

        assertThat(repo.countBy(new ProjectFilter())).isEqualTo(4L);
    }

    @Test
    void requireReturnsTheProjectPo() {
        when(dao.findById(11L)).thenReturn(project(11L, "backend"));

        assertThat(repo.require(11L).getPath()).isEqualTo("backend");
    }

    @Test
    void createDerivesRootSpaceAndFullPathFromTheSpace() {
        var root = space(SPACE_ID, "group");
        root.setParentIds(new Long[0]);
        when(spaceDao.findById(SPACE_ID)).thenReturn(root);
        when(dao.existsBySpaceIdAndPath(SPACE_ID, "backend", null)).thenReturn(false);
        doAnswer(inv -> {
            inv.<ProjectPO>getArgument(0).setId(11L);
            return 1;
        }).when(dao).insert(any(ProjectPO.class));

        var po = repo.create(SPACE_ID, form("backend"));

        assertThat(po.getRootSpaceId()).isEqualTo(SPACE_ID);
        assertThat(po.getFullPath()).isEqualTo("group/backend");
        assertThat(po.getVisibility()).isEqualTo(Visibility.PRIVATE);
        assertThat(po.getDescription()).isEmpty();
        assertThat(po.getArchived()).isFalse();
        assertThat(po.getAvatarRevision()).isZero();
        verify(activities).publish(any());
    }

    @Test
    void createUsesTheFirstParentAsRootSpace() {
        var child = space(SPACE_ID, "group/child");
        child.setParentIds(new Long[]{9L, SPACE_ID});
        when(spaceDao.findById(SPACE_ID)).thenReturn(child);
        when(dao.existsBySpaceIdAndPath(SPACE_ID, "backend", null)).thenReturn(false);
        doAnswer(inv -> {
            inv.<ProjectPO>getArgument(0).setId(11L);
            return 1;
        }).when(dao).insert(any(ProjectPO.class));

        var po = repo.create(SPACE_ID, form("backend"));

        assertThat(po.getRootSpaceId()).isEqualTo(9L);
        assertThat(po.getFullPath()).isEqualTo("group/child/backend");
    }

    @Test
    void createRejectsAnUnknownSpace() {
        when(spaceDao.findById(SPACE_ID)).thenReturn(null);

        assertThatThrownBy(() -> repo.create(SPACE_ID, form("backend")))
                .isInstanceOf(BusinessException.class);

        verify(dao, never()).insert(any(ProjectPO.class));
    }

    @Test
    void updateWritesTheBaseFieldsAndRepublishes() {
        var before = project(11L, "backend");
        when(dao.findById(11L)).thenReturn(before);
        var form = new ProjectUpdateForm();
        form.setName("Renamed");
        form.setDescription("desc");

        repo.update(11L, form);

        verify(dao).updateBase(eq(11L), eq("Renamed"), eq("desc"), any());
        verify(activities).publish(any());
    }

    @Test
    void patchVisibilityRecordsTheTransition() {
        var before = project(11L, "backend");
        before.setVisibility(Visibility.PUBLIC);
        when(dao.findById(11L)).thenReturn(before);

        repo.patchVisibility(11L, Visibility.INTERNAL);

        verify(dao).updateVisibility(eq(11L), eq(Visibility.INTERNAL), any());
        verify(activities).publish(any());
    }

    @Test
    void requireNotArchivedRejectsMissingAndArchivedProjects() {
        var active = project(11L, "backend");
        active.setArchived(false);
        when(dao.findById(11L)).thenReturn(active);
        var archived = project(12L, "frontend");
        archived.setArchived(true);
        when(dao.findById(12L)).thenReturn(archived);

        repo.requireNotArchived(11L);
        assertThatThrownBy(() -> repo.requireNotArchived(12L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Project archived");
        assertThatThrownBy(() -> repo.requireNotArchived(null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Project not found");
    }

    @Test
    void patchArchivedPublishesWhicheverDirectionItMoved() {
        when(dao.findById(11L)).thenReturn(project(11L, "backend"));
        when(dao.updateArchived(11L, true, auth)).thenReturn(1);
        when(dao.updateArchived(11L, false, auth)).thenReturn(1);

        repo.patchArchived(11L, true);
        repo.patchArchived(11L, false);

        verify(dao).updateArchived(eq(11L), eq(true), any());
        verify(dao).updateArchived(eq(11L), eq(false), any());
        verify(activities, times(2)).publish(any());
    }

    @Test
    void patchArchivedThrowsStateConflictWhenTheRowIsGone() {
        when(dao.findById(11L)).thenReturn(project(11L, "backend"));
        when(dao.updateArchived(11L, true, auth)).thenReturn(0);

        assertBusinessFailure("CONSOLE_PROJECT_STATE_CONFLICT", () -> repo.patchArchived(11L, true));
        verifyNoInteractions(activities, audits);
    }

    @Test
    void syncRootSpaceIdsOnNoSpaceTouchesNothing() {
        repo.syncRootSpaceIds(List.of());

        verifyNoInteractions(dao);
    }

    @Test
    void syncRootSpaceIdsWritesTheRootSpaceOfEverySpace() {
        var child = space(7L, "g/child");
        child.setParentIds(new Long[]{5L, 7L});

        repo.syncRootSpaceIds(List.of(child));

        verify(dao).updateRootSpaceIdBySpaceIds(eq(List.of(7L)), eq(5L), any());
    }

    @Test
    void recomputeFullPathsOnNoSpaceTouchesNothing() {
        repo.recomputeFullPaths(List.of());

        verifyNoInteractions(dao);
    }

    @Test
    void recomputeFullPathsWritesOnlyTheRowsWhoseFullPathMoved() {
        var stale = project(11L, "backend");
        stale.setFullPath("old/backend");
        var fresh = project(12L, "frontend");
        fresh.setFullPath("group/frontend");
        when(dao.listActiveBySpaceIds(anyCollection())).thenReturn(List.of(stale, fresh));

        repo.recomputeFullPaths(List.of(space(SPACE_ID, "group")));

        verify(dao).updateFullPath(eq(11L), eq("group/backend"), any());
        verify(dao, never()).updateFullPath(eq(12L), any(), any());
    }

    @Test
    void deleteByIdPublishesProjectActivityAndAudit() {
        when(dao.findById(11L)).thenReturn(project(11L, "backend"));

        repo.deleteById(11L);

        verify(dao).deleteById(eq(11L), any());
        verify(activities).publish(any());
        verify(audits).publish(any());
    }

    @Test
    void createPublishesTypedProjectCreatedActivity() {
        var root = space(SPACE_ID, "group");
        root.setParentIds(new Long[0]);
        when(spaceDao.findById(SPACE_ID)).thenReturn(root);
        when(dao.existsBySpaceIdAndPath(SPACE_ID, "backend", null)).thenReturn(false);
        doAnswer(inv -> {
            inv.<ProjectPO>getArgument(0).setId(11L);
            return 1;
        }).when(dao).insert(any(ProjectPO.class));

        repo.create(SPACE_ID, form("backend"));

        var event = captureActivity();
        assertThat(event.projectId()).isEqualTo(11L);
        assertThat(event.eventType()).isEqualTo(ProjectActivityType.PROJECT_CREATED);
        var data = (ProjectCreatedData) event.data();
        assertThat(data.name()).isEqualTo("backend");
        assertThat(data.visibility()).isEqualTo(Visibility.PRIVATE);
    }

    @Test
    void updatePublishesTypedActivityAndAuditWithTheNewName() {
        var form = new ProjectUpdateForm();
        form.setName("Renamed");
        form.setDescription("desc");
        when(dao.findById(11L)).thenReturn(project(11L, "backend"));

        repo.update(11L, form);

        var activity = captureActivity();
        assertThat(activity.eventType()).isEqualTo(ProjectActivityType.PROJECT_UPDATED);
        var activityData = (ProjectUpdatedData) activity.data();
        assertThat(activityData.name()).isEqualTo("Renamed");

        var audit = captureAudit();
        assertThat(audit.eventType()).isEqualTo(SysAuditType.PROJECT_UPDATED);
        var auditData = (org.febit.libci.platform.console.model.audit.data.ProjectUpdatedData) audit.data();
        assertThat(auditData.name()).isEqualTo("Renamed");
    }

    @Test
    void patchPathPublishesTypedActivityAndAuditWithFromAndTo() {
        when(dao.findById(11L)).thenReturn(project(11L, "backend"));
        when(spaceDao.findById(SPACE_ID)).thenReturn(space(SPACE_ID, "group"));
        when(dao.existsBySpaceIdAndPath(SPACE_ID, "renamed", 11L)).thenReturn(false);

        repo.patchPath(11L, "renamed");

        var activity = captureActivity();
        assertThat(activity.eventType()).isEqualTo(ProjectActivityType.PROJECT_PATH_CHANGED);
        var activityData = (ProjectPathChangedData) activity.data();
        assertThat(activityData.from()).isEqualTo("backend");
        assertThat(activityData.to()).isEqualTo("renamed");

        var audit = captureAudit();
        assertThat(audit.eventType()).isEqualTo(SysAuditType.PROJECT_PATH_CHANGED);
        var auditData = (org.febit.libci.platform.console.model.audit.data.ProjectPathChangedData) audit.data();
        assertThat(auditData.name()).isEqualTo("project-11");
        assertThat(auditData.from()).isEqualTo("backend");
        assertThat(auditData.to()).isEqualTo("renamed");
    }

    @Test
    void patchVisibilityPublishesTypedActivityAndAuditWithFromAndTo() {
        var before = project(11L, "backend");
        before.setVisibility(Visibility.PUBLIC);
        when(dao.findById(11L)).thenReturn(before);

        repo.patchVisibility(11L, Visibility.INTERNAL);

        var activity = captureActivity();
        assertThat(activity.eventType()).isEqualTo(ProjectActivityType.PROJECT_VISIBILITY_CHANGED);
        var activityData = (ProjectVisibilityChangedData) activity.data();
        assertThat(activityData.from()).isEqualTo(Visibility.PUBLIC);
        assertThat(activityData.to()).isEqualTo(Visibility.INTERNAL);

        var audit = captureAudit();
        assertThat(audit.eventType()).isEqualTo(SysAuditType.PROJECT_VISIBILITY_CHANGED);
        var auditData = (org.febit.libci.platform.console.model.audit.data.ProjectVisibilityChangedData) audit.data();
        assertThat(auditData.name()).isEqualTo("project-11");
        assertThat(auditData.from()).isEqualTo(Visibility.PUBLIC);
        assertThat(auditData.to()).isEqualTo(Visibility.INTERNAL);
    }

    @Test
    void patchArchivedTruePublishesTypedArchivedActivityAndAudit() {
        when(dao.findById(11L)).thenReturn(project(11L, "backend"));
        when(dao.updateArchived(11L, true, auth)).thenReturn(1);

        repo.patchArchived(11L, true);

        var activity = captureActivity();
        assertThat(activity.eventType()).isEqualTo(ProjectActivityType.PROJECT_ARCHIVED);
        assertThat(activity.data()).isInstanceOf(ProjectArchivedData.class);

        var audit = captureAudit();
        assertThat(audit.eventType()).isEqualTo(SysAuditType.PROJECT_ARCHIVED);
        var auditData = (org.febit.libci.platform.console.model.audit.data.ProjectArchivedData) audit.data();
        assertThat(auditData.name()).isEqualTo("project-11");
    }

    @Test
    void patchArchivedFalsePublishesTypedUnarchivedActivityAndAudit() {
        when(dao.findById(11L)).thenReturn(project(11L, "backend"));
        when(dao.updateArchived(11L, false, auth)).thenReturn(1);

        repo.patchArchived(11L, false);

        var activity = captureActivity();
        assertThat(activity.eventType()).isEqualTo(ProjectActivityType.PROJECT_UNARCHIVED);
        assertThat(activity.data()).isInstanceOf(ProjectUnarchivedData.class);

        var audit = captureAudit();
        assertThat(audit.eventType()).isEqualTo(SysAuditType.PROJECT_UNARCHIVED);
        var auditData = (org.febit.libci.platform.console.model.audit.data.ProjectUnarchivedData) audit.data();
        assertThat(auditData.name()).isEqualTo("project-11");
    }

    @Test
    void deleteByIdPublishesTypedActivityAndAuditPayloads() {
        when(dao.findById(11L)).thenReturn(project(11L, "backend"));

        repo.deleteById(11L);

        var activity = captureActivity();
        assertThat(activity.eventType()).isEqualTo(ProjectActivityType.PROJECT_DELETED);
        assertThat(activity.data()).isInstanceOf(ProjectDeletedData.class);

        var audit = captureAudit();
        assertThat(audit.eventType()).isEqualTo(SysAuditType.PROJECT_DELETED);
        var auditData = (org.febit.libci.platform.console.model.audit.data.ProjectDeletedData) audit.data();
        assertThat(auditData.name()).isEqualTo("project-11");
        assertThat(auditData.path()).isEqualTo("backend");
    }
}
