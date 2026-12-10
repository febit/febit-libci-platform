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
import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;
import org.febit.libci.platform.common.domain.activity.ProjectActivityType;
import org.febit.libci.platform.common.domain.audit.SysAuditEvent;
import org.febit.libci.platform.common.domain.audit.SysAuditType;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.ResourceType;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.common.domain.runner.RunnerAccessLevel;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.cache.RunnerFetchCacheEvict;
import org.febit.libci.platform.console.model.activity.data.RunnerBoundData;
import org.febit.libci.platform.console.model.audit.data.SystemRunnerCreatedData;
import org.febit.libci.platform.console.model.audit.data.SystemRunnerStatusChangedData;
import org.febit.libci.platform.console.model.audit.data.SystemRunnerUpdatedData;
import org.febit.libci.platform.console.model.runner.RunnerBasicUpdateForm;
import org.febit.libci.platform.console.model.runner.RunnerCreateForm;
import org.febit.libci.platform.console.model.runner.RunnerFilter;
import org.febit.libci.platform.console.model.runner.RunnerMaintenanceCounts;
import org.febit.libci.platform.console.model.runner.RunnerMaintenanceForm;
import org.febit.libci.platform.console.model.runner.ScopedRunnerStub;
import org.febit.libci.platform.console.repository.dao.AccountDao;
import org.febit.libci.platform.console.repository.dao.RunnerDao;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.jmodel.po.RunnerPO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RunnerRepoTest {

    @Mock
    private AppAuth auth;
    @Mock
    private RunnerDao dao;
    @Mock
    private AccountDao accountDao;
    @Mock
    private AuthingCache cache;
    @Mock
    private RunnerFetchCacheEvict fetchCacheEvict;
    @Mock
    private Activities activities;
    @Mock
    private Audits audits;
    @Mock
    private IssuedCredentialRegistry registry;
    @Mock
    private ArchivedGuard guard;

    @InjectMocks
    private RunnerRepo repo;

    private static RunnerPO runner(long id, RunnerScope scope, Long projectId, Long gitRepoId) {
        var po = new RunnerPO();
        po.setId(id);
        po.setName("runner-" + id);
        po.setScope(scope);
        po.setProjectId(projectId);
        po.setGitRepoId(gitRepoId);
        return po;
    }

    @Test
    void searchReturnsThePageFromTheDao() {
        var rows = List.of(runner(1L, RunnerScope.SYSTEM, null, null));
        var page = Page.of(1, 20, 1, rows);
        when(dao.page(any(Pagination.class), any(SearchForm.class))).thenReturn(page);

        assertThat(repo.search(Pagination.of(1, 20), new RunnerFilter())).isSameAs(page);
    }

    @Test
    void listReturnsTheStoredRows() {
        var rows = List.of(runner(1L, RunnerScope.SYSTEM, null, null));
        when(dao.listBy(any(SearchForm.class))).thenReturn(rows);

        assertThat(repo.list(new RunnerFilter())).isSameAs(rows);
    }

    @Test
    void countByAndCountByMaintenancePassThrough() {
        var counts = new RunnerMaintenanceCounts(3, 1, 2, 0);
        when(dao.countBy(any(RunnerFilter.class))).thenReturn(3L);
        when(dao.countByMaintenance()).thenReturn(counts);

        assertThat(repo.countBy(new RunnerFilter())).isEqualTo(3L);
        assertThat(repo.countByMaintenance()).isSameAs(counts);
    }

    @Test
    void createSystemRunnerDefaultsTheOptionalFlagsAndAuditsSystem() {
        var stub = ScopedRunnerStub.ofSystem(1L);
        when(cache.resolveProjectId(ResourceType.RUNNER, stub)).thenReturn(null);
        doAnswer(inv -> {
            inv.<RunnerPO>getArgument(0).setId(1L);
            return 1;
        }).when(dao).insert(any(RunnerPO.class));
        var form = new RunnerCreateForm();
        form.setName("runner");
        form.setAccessLevel(RunnerAccessLevel.REF_PROTECTED);

        var po = repo.create(stub, form);

        assertThat(po.getScope()).isEqualTo(RunnerScope.SYSTEM);
        assertThat(po.getEnabled()).isTrue();
        assertThat(po.getLocked()).isFalse();
        assertThat(po.getRunUntagged()).isFalse();
        assertThat(po.getTags()).isEmpty();
        var captor = forClass(SysAuditEvent.Builder.class);
        verify(audits).publish(captor.capture());
        var event = captor.getValue().build();
        assertThat(event.eventType()).isEqualTo(SysAuditType.SYSTEM_RUNNER_CREATED);
        var data = (SystemRunnerCreatedData) event.data();
        assertThat(data.runnerName()).isEqualTo("runner");
        assertThat(data.runnerId()).isEqualTo(1L);
        assertThat(data.accessLevel()).isEqualTo(RunnerAccessLevel.REF_PROTECTED);
        verifyNoInteractions(activities);
    }

    @Test
    void createScopedRunnerPublishesTheBindingOnly() {
        Long repoId = 9101L;
        var stub = ScopedRunnerStub.ofGitRepo(repoId, 1L);
        when(cache.resolveProjectId(ResourceType.RUNNER, stub)).thenReturn(7L);
        doAnswer(inv -> {
            inv.<RunnerPO>getArgument(0).setId(1L);
            return 1;
        }).when(dao).insert(any(RunnerPO.class));
        var form = new RunnerCreateForm();
        form.setName("runner");
        form.setAccessLevel(RunnerAccessLevel.NOT_PROTECTED);

        var po = repo.create(stub, form);

        assertThat(po.getScope()).isEqualTo(RunnerScope.GIT_REPO);
        assertThat(po.getGitRepoId()).isEqualTo(repoId);
        var captor = forClass(ProjectActivityEvent.Builder.class);
        verify(activities).publish(captor.capture());
        var event = captor.getValue().build();
        assertThat(event.eventType()).isEqualTo(ProjectActivityType.RUNNER_BOUND);
        assertThat(event.projectId()).isEqualTo(7L);
        var data = (RunnerBoundData) event.data();
        assertThat(data.runnerName()).isEqualTo("runner");
        assertThat(data.runnerId()).isEqualTo(1L);
        assertThat(data.accessLevel()).isEqualTo(RunnerAccessLevel.NOT_PROTECTED);
        verifyNoInteractions(audits);
    }

    @Test
    void createProjectRunnerPublishesTheBindingData() {
        var stub = ScopedRunnerStub.ofProject(7L, 1L);
        when(cache.resolveProjectId(ResourceType.RUNNER, stub)).thenReturn(7L);
        doAnswer(inv -> {
            inv.<RunnerPO>getArgument(0).setId(1L);
            return 1;
        }).when(dao).insert(any(RunnerPO.class));
        var form = new RunnerCreateForm();
        form.setName("project-runner");
        form.setAccessLevel(RunnerAccessLevel.REF_PROTECTED);

        repo.create(stub, form);

        var captor = forClass(ProjectActivityEvent.Builder.class);
        verify(activities).publish(captor.capture());
        var event = captor.getValue().build();
        assertThat(event.eventType()).isEqualTo(ProjectActivityType.RUNNER_BOUND);
        var data = (RunnerBoundData) event.data();
        assertThat(data.runnerName()).isEqualTo("project-runner");
        assertThat(data.runnerId()).isEqualTo(1L);
        assertThat(data.accessLevel()).isEqualTo(RunnerAccessLevel.REF_PROTECTED);
        verifyNoInteractions(audits);
    }

    @Test
    void updateMaintenanceDelegatesAndRepublishesForASystemRunner() {
        var stub = ScopedRunnerStub.ofSystem(1L);
        var updated = runner(1L, RunnerScope.SYSTEM, null, null);
        updated.setAccessLevel(RunnerAccessLevel.REF_PROTECTED);
        when(dao.findById(1L)).thenReturn(updated);
        var form = new RunnerMaintenanceForm();
        form.setEnabled(false);
        form.setLocked(true);

        repo.updateMaintenance(stub, form);

        verify(dao).updateMaintenance(eq(1L), eq(false), eq(true), any(), any());
        verify(fetchCacheEvict).evict(1L);
        var captor = forClass(SysAuditEvent.Builder.class);
        verify(audits).publish(captor.capture());
        var event = captor.getValue().build();
        assertThat(event.eventType()).isEqualTo(SysAuditType.SYSTEM_RUNNER_STATUS_CHANGED);
        var data = (SystemRunnerStatusChangedData) event.data();
        assertThat(data.runnerName()).isEqualTo("runner-1");
        assertThat(data.runnerId()).isEqualTo(1L);
        assertThat(data.accessLevel()).isEqualTo(RunnerAccessLevel.REF_PROTECTED);
    }

    @Test
    void updateBasicOfSystemRunnerIsRecordedOnSystemAudit() {
        var po = runner(1L, RunnerScope.SYSTEM, null, null);
        po.setAccessLevel(RunnerAccessLevel.REF_PROTECTED);
        when(dao.findById(1L)).thenReturn(po);

        repo.updateBasic(ScopedRunnerStub.ofSystem(1L), new RunnerBasicUpdateForm());

        verify(fetchCacheEvict).evict(1L);
        var captor = forClass(SysAuditEvent.Builder.class);
        verify(audits).publish(captor.capture());
        var event = captor.getValue().build();
        assertThat(event.eventType()).isEqualTo(SysAuditType.SYSTEM_RUNNER_UPDATED);
        var data = (SystemRunnerUpdatedData) event.data();
        assertThat(data.runnerName()).isEqualTo("runner-1");
        assertThat(data.runnerId()).isEqualTo(1L);
        assertThat(data.accessLevel()).isEqualTo(RunnerAccessLevel.REF_PROTECTED);
    }

    @Test
    void updateBasicOfProjectRunnerIsNotRecordedOnSystemAudit() {
        when(dao.findById(1L)).thenReturn(runner(1L, RunnerScope.PROJECT, 7L, null));

        repo.updateBasic(ScopedRunnerStub.ofProject(7L, 1L), new RunnerBasicUpdateForm());

        verify(audits, never()).publish(any());
    }

    @Test
    void deleteByIdRecordsTheUnboundActivityAndTheSystemAudit() {
        var po = runner(1L, RunnerScope.SYSTEM, 7L, null);
        when(dao.findById(1L)).thenReturn(po);

        repo.deleteById(1L);

        verify(activities).publish(any());
        verify(audits).publish(any());
        verify(registry).revokeBySubject(IssuedCredentialSubjectType.RUNNER, "1");
        verify(dao).deleteById(eq(1L), any());
        verify(fetchCacheEvict).evict(1L);
    }

    @Test
    void deregisterByProjectRevokesCredentialsOfActiveRunners() {
        var rows = List.of(
                runner(1L, RunnerScope.PROJECT, 7L, null),
                runner(2L, RunnerScope.PROJECT, 7L, null)
        );
        when(dao.listActiveByProject(7L)).thenReturn(rows);

        repo.deregisterByProject(7L);

        verify(registry).revokeBySubject(IssuedCredentialSubjectType.RUNNER, "1");
        verify(registry).revokeBySubject(IssuedCredentialSubjectType.RUNNER, "2");
        verify(dao).deregisterByProject(eq(7L), any());
        verify(fetchCacheEvict).evict(1L);
        verify(fetchCacheEvict).evict(2L);

        var ordered = inOrder(dao, registry);
        ordered.verify(dao).listActiveByProject(7L);
        ordered.verify(registry).revokeBySubject(IssuedCredentialSubjectType.RUNNER, "1");
        ordered.verify(registry).revokeBySubject(IssuedCredentialSubjectType.RUNNER, "2");
        ordered.verify(dao).deregisterByProject(eq(7L), any());
    }

    @Test
    void deregisterByRepoIdsRevokesCredentialsOfActiveRunners() {
        var rows = List.of(runner(3L, RunnerScope.GIT_REPO, null, 9101L));
        when(dao.listActiveByRepoIds(List.of(9101L))).thenReturn(rows);

        repo.deregisterByRepoIds(List.of(9101L));

        verify(registry).revokeBySubject(IssuedCredentialSubjectType.RUNNER, "3");
        verify(dao).deregisterByRepoIds(eq(List.of(9101L)), any());
        verify(fetchCacheEvict).evict(3L);

        var ordered = inOrder(dao, registry);
        ordered.verify(dao).listActiveByRepoIds(List.of(9101L));
        ordered.verify(registry).revokeBySubject(IssuedCredentialSubjectType.RUNNER, "3");
        ordered.verify(dao).deregisterByRepoIds(eq(List.of(9101L)), any());
    }

    @Test
    void gitRepoViewRequireRejectsARunnerOfAnotherRepo() {
        Long otherRepo = 9102L;
        Long mine = 9103L;
        when(dao.findById(1L)).thenReturn(runner(1L, RunnerScope.GIT_REPO, null, otherRepo));

        assertThatThrownBy(() -> repo.gitRepoView().require(mine, 1L))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void requireReturnsRunnerOwnedByStubScope() {
        var po = runner(1L, RunnerScope.PROJECT, 7L, null);
        when(dao.findById(1L)).thenReturn(po);

        assertSame(po, repo.require(ScopedRunnerStub.ofProject(7L, 1L)));
        assertSame(po, repo.projectView().require(7L, 1L));
    }

    @Test
    void requireRejectsRunnerOutsideStubScope() {
        when(dao.findById(1L)).thenReturn(runner(1L, RunnerScope.GIT_REPO, null, 9999L));

        assertThatThrownBy(() -> repo.systemView().require(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("not in SYSTEM scope");
    }

    @Test
    void requireRejectsRunnerOwnedByAnotherProject() {
        when(dao.findById(1L)).thenReturn(runner(1L, RunnerScope.PROJECT, 8L, null));

        assertThatThrownBy(() -> repo.require(ScopedRunnerStub.ofProject(7L, 1L)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("not in project");
    }

    @Test
    void requireRejectsRunnerOwnedByAnotherGitRepo() {
        when(dao.findById(1L)).thenReturn(runner(1L, RunnerScope.GIT_REPO, null, 9999L));

        assertThatThrownBy(() -> repo.gitRepoView().require(8888L, 1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("not in git-repo");
    }

    @Test
    void requireFailsWhenRunnerIsGone() {
        when(dao.findById(1L)).thenReturn(null);

        assertThatThrownBy(() -> repo.systemView().require(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Runner not found");
    }

    @Test
    void checkPassesWithoutLoadingTheRunner() {
        when(dao.existsInScope(RunnerScope.PROJECT, 7L, null, 1L)).thenReturn(true);

        repo.projectView().check(7L, 1L);

        verify(dao, never()).findById(any());
    }

    @Test
    void checkFailsWhenRunnerIsGone() {
        when(dao.existsInScope(RunnerScope.SYSTEM, null, null, 1L)).thenReturn(false);
        when(dao.findById(1L)).thenReturn(null);

        assertThatThrownBy(() -> repo.systemView().check(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Runner not found");
    }

    @Test
    void checkRejectsRunnerOutsideStubScope() {
        when(dao.existsInScope(RunnerScope.SYSTEM, null, null, 1L)).thenReturn(false);
        when(dao.findById(1L)).thenReturn(runner(1L, RunnerScope.PROJECT, 7L, null));

        assertThatThrownBy(() -> repo.systemView().check(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("not in SYSTEM scope");
    }

    @Test
    void updateBasicAppliesFormToScopedRunner() {
        var po = runner(1L, RunnerScope.PROJECT, 7L, null);
        when(dao.findById(1L)).thenReturn(po);
        var form = new RunnerBasicUpdateForm();
        form.setName("renamed");

        repo.updateBasic(ScopedRunnerStub.ofProject(7L, 1L), form);

        verify(dao).updateBase(eq(1L), eq("renamed"), any(), any());
        verify(dao).updatePolicy(eq(1L), any(), any(), any(), any());
        verify(dao).updateTags(eq(1L), any(), any());
    }

    @Test
    void updateBasicRejectsRunnerOutsideStubScope() {
        when(dao.findById(1L)).thenReturn(runner(1L, RunnerScope.SYSTEM, null, null));

        assertThatThrownBy(() -> repo.updateBasic(ScopedRunnerStub.ofProject(7L, 1L), new RunnerBasicUpdateForm()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("not in PROJECT scope");

        verify(dao, never()).updateBase(any(), any(), any(), any());
    }

    @Test
    void deleteOfSystemRunnerIsNotRecordedAsProjectActivity() {
        when(dao.findById(1L)).thenReturn(runner(1L, RunnerScope.SYSTEM, null, null));

        repo.deleteById(1L);

        verify(activities, never()).publish(any());
        verify(dao).deleteById(eq(1L), any());
    }

    @Test
    void deleteOfSystemRunnerIsRecordedOnSystemAudit() {
        when(dao.findById(1L)).thenReturn(runner(1L, RunnerScope.SYSTEM, null, null));

        repo.deleteById(1L);

        var captor = forClass(SysAuditEvent.Builder.class);
        verify(audits).publish(captor.capture());
        assertEquals(SysAuditType.SYSTEM_RUNNER_DELETED, captor.getValue().build().eventType());
    }

    @Test
    void deleteOfProjectRunnerIsNotRecordedOnSystemAudit() {
        when(dao.findById(1L)).thenReturn(runner(1L, RunnerScope.PROJECT, 7L, null));

        repo.deleteById(1L);

        verify(audits, never()).publish(any());
    }
}
