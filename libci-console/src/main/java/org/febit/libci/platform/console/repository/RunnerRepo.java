/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.audit.SysAuditDataBuilder;
import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.ResourceType;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.common.util.Transactionals;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.cache.RunnerFetchCacheEvict;
import org.febit.libci.platform.console.model.activity.data.RunnerBoundData;
import org.febit.libci.platform.console.model.activity.data.RunnerUnboundData;
import org.febit.libci.platform.console.model.audit.data.SystemRunnerCreatedData;
import org.febit.libci.platform.console.model.audit.data.SystemRunnerDeletedData;
import org.febit.libci.platform.console.model.audit.data.SystemRunnerStatusChangedData;
import org.febit.libci.platform.console.model.audit.data.SystemRunnerUpdatedData;
import org.febit.libci.platform.console.model.runner.RunnerBasicUpdateForm;
import org.febit.libci.platform.console.model.runner.RunnerCreateForm;
import org.febit.libci.platform.console.model.runner.RunnerFilter;
import org.febit.libci.platform.console.model.runner.RunnerMaintenanceCounts;
import org.febit.libci.platform.console.model.runner.RunnerMaintenanceForm;
import org.febit.libci.platform.console.model.runner.ScopedRunnerStub;
import org.febit.libci.platform.console.repository.dao.RunnerDao;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.jmodel.po.RunnerPO;

import lombok.experimental.Accessors;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static org.febit.lang.util.Defaults.nvl;

@Repository
@lombok.RequiredArgsConstructor
@Accessors(fluent = true)
public class RunnerRepo {

    private final AppAuth auth;
    private final RunnerDao dao;
    private final AuthingCache cache;
    private final RunnerFetchCacheEvict fetchCacheEvict;
    private final Activities activities;
    private final Audits audits;
    private final IssuedCredentialRegistry registry;
    private final ArchivedGuard guard;

    @lombok.Getter
    private final SystemView systemView = new SystemView();
    @lombok.Getter
    private final ProjectView projectView = new ProjectView();
    @lombok.Getter
    private final GitRepoView gitRepoView = new GitRepoView();

    private static void requireScope(RunnerPO po, RunnerScope expected) {
        Errors.BAD_REQUEST.whenFalse(
                expected.equals(po.getScope()),
                "Runner {0} is not in {1} scope", po.getId(), expected
        );
    }

    public RunnerPO require(ScopedRunnerStub stub) {
        var po = requireById(stub.id());
        switch (stub) {
            case ScopedRunnerStub.System s -> requireScope(po, RunnerScope.SYSTEM);
            case ScopedRunnerStub.Project p -> {
                requireScope(po, RunnerScope.PROJECT);
                Errors.BAD_REQUEST.whenFalse(
                        p.projectId().equals(po.getProjectId()),
                        "Runner {0} is not in project {1}", stub.id(), p.projectId()
                );
            }
            case ScopedRunnerStub.GitRepo r -> {
                requireScope(po, RunnerScope.GIT_REPO);
                Errors.BAD_REQUEST.whenFalse(
                        r.gitRepoId().equals(po.getGitRepoId()),
                        "Runner {0} is not in git-repo {1}", stub.id(), r.gitRepoId()
                );
            }
        }
        return po;
    }

    public void check(ScopedRunnerStub stub) {
        if (existsInScope(stub)) {
            return;
        }
        require(stub);
    }

    public Page<RunnerPO> search(Pagination page, RunnerFilter form) {
        return dao.page(page, form);
    }

    public List<RunnerPO> list(RunnerFilter form) {
        return dao.listBy(form);
    }

    public long countBy(RunnerFilter form) {
        return dao.countBy(form);
    }

    public RunnerMaintenanceCounts countByMaintenance() {
        return dao.countByMaintenance();
    }

    @Transactional(rollbackFor = Exception.class)
    public RunnerPO create(ScopedRunnerStub stub, RunnerCreateForm form) {
        var po = new RunnerPO();
        switch (stub) {
            case ScopedRunnerStub.System s -> po.setScope(RunnerScope.SYSTEM);
            case ScopedRunnerStub.Project p -> {
                po.setScope(RunnerScope.PROJECT);
                po.setProjectId(p.projectId());
            }
            case ScopedRunnerStub.GitRepo r -> {
                po.setScope(RunnerScope.GIT_REPO);
                po.setGitRepoId(r.gitRepoId());
            }
        }
        requireActive(po);
        applyCreateForm(po, form);
        po.created(auth);
        dao.insert(po);

        var projectId = cache.resolveProjectId(ResourceType.RUNNER, stub);
        if (projectId != null) {
            activities.publish(RunnerBoundData.builder()
                    .runnerName(po.getName())
                    .runnerId(po.getId())
                    .accessLevel(form.getAccessLevel())
                    .toEvent(projectId, ObjectRef.of(po))
            );
        } else {
            publishSystemRunner(po, SystemRunnerCreatedData.builder()
                    .runnerName(po.getName())
                    .runnerId(po.getId())
                    .accessLevel(po.getAccessLevel())
            );
        }
        return po;
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateBasic(ScopedRunnerStub stub, RunnerBasicUpdateForm form) {
        var po = require(stub);
        requireActive(po);
        dao.updateBase(stub.id(), form.getName(), form.getDescription(), auth);
        dao.updatePolicy(
                stub.id(),
                form.getAccessLevel(),
                form.getRunUntagged(),
                form.getTimeoutMaxSec(),
                auth
        );
        dao.updateTags(stub.id(), form.getTags(), auth);
        Transactionals.afterCommit(() -> fetchCacheEvict.evict(stub.id()));
        publishSystemRunner(po, SystemRunnerUpdatedData.builder()
                .runnerName(po.getName())
                .runnerId(po.getId())
                .accessLevel(po.getAccessLevel())
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateMaintenance(ScopedRunnerStub stub, RunnerMaintenanceForm form) {
        var po = require(stub);
        requireActive(po);
        dao.updateMaintenance(
                stub.id(),
                form.getEnabled(),
                form.getLocked(),
                form.getMaintenanceNote(),
                auth
        );
        Transactionals.afterCommit(() -> fetchCacheEvict.evict(stub.id()));
        publishSystemRunner(po, SystemRunnerStatusChangedData.builder()
                .runnerName(po.getName())
                .runnerId(po.getId())
                .accessLevel(po.getAccessLevel())
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Long id) {
        var po = requireById(id);
        requireActive(po);
        revokeCredential(po);
        publishUnbound(po);
        publishSystemRunner(po, SystemRunnerDeletedData.builder()
                .runnerName(po.getName())
                .runnerId(po.getId())
                .accessLevel(po.getAccessLevel())
        );
        dao.deleteById(id, auth);
        Transactionals.afterCommit(() -> fetchCacheEvict.evict(id));
    }

    @Transactional(rollbackFor = Exception.class)
    public void deregisterByProject(Long projectId) {
        var runners = dao.listActiveByProject(projectId);
        runners.forEach(this::revokeCredential);
        dao.deregisterByProject(projectId, auth);
        Transactionals.afterCommit(() -> runners.forEach(po -> fetchCacheEvict.evict(po.getId())));
    }

    @Transactional(rollbackFor = Exception.class)
    public void deregisterByRepoIds(List<Long> repoIds) {
        var runners = dao.listActiveByRepoIds(repoIds);
        runners.forEach(this::revokeCredential);
        dao.deregisterByRepoIds(repoIds, auth);
        Transactionals.afterCommit(() -> runners.forEach(po -> fetchCacheEvict.evict(po.getId())));
    }

    private void requireActive(RunnerPO po) {
        if (po.getScope() == RunnerScope.SYSTEM) {
            return;
        }
        var projectId = po.getProjectId();
        if (projectId != null) {
            guard.requireProjectActive(projectId);
        }
        var gitRepoId = po.getGitRepoId();
        if (gitRepoId != null) {
            guard.requireRepoActive(gitRepoId);
        }
    }

    private void revokeCredential(RunnerPO po) {
        registry.revokeBySubject(IssuedCredentialSubjectType.RUNNER, String.valueOf(po.getId()));
    }

    private RunnerPO requireById(Long id) {
        var po = dao.findById(id);
        Errors.NOT_FOUND.whenNull(po, "Runner not found: {0}", id);
        assert po != null;
        return po;
    }

    private boolean existsInScope(ScopedRunnerStub stub) {
        return switch (stub) {
            case ScopedRunnerStub.System s ->
                    dao.existsInScope(RunnerScope.SYSTEM, null, null, s.id());
            case ScopedRunnerStub.Project p ->
                    dao.existsInScope(RunnerScope.PROJECT, p.projectId(), null, p.id());
            case ScopedRunnerStub.GitRepo r ->
                    dao.existsInScope(RunnerScope.GIT_REPO, null, r.gitRepoId(), r.id());
        };
    }

    private void applyCreateForm(RunnerPO po, RunnerCreateForm form) {
        po.setName(form.getName());
        po.setAccessLevel(form.getAccessLevel());
        po.setLocked(nvl(form.getLocked(), false));
        po.setRunUntagged(nvl(form.getRunUntagged(), false));
        po.setEnabled(nvl(form.getEnabled(), true));
        po.setTimeoutMaxSec(form.getTimeoutMaxSec());
        po.setTags(nvl(form.getTags(), List.of()));
        po.setDescription(form.getDescription());
        po.setMaintenanceNote(form.getMaintenanceNote());
    }

    private void publishUnbound(RunnerPO po) {
        var projectId = projectIdOf(po);
        if (projectId == null) {
            return;
        }
        activities.publish(RunnerUnboundData.builder()
                .runnerName(po.getName())
                .runnerId(po.getId())
                .toEvent(projectId, ObjectRef.of(po))
        );
    }

    private void publishSystemRunner(RunnerPO po, SysAuditDataBuilder builder) {
        if (po.getScope() != RunnerScope.SYSTEM) {
            return;
        }
        audits.publish(builder.toEvent(ObjectRef.of(po)));
    }

    private @Nullable Long projectIdOf(RunnerPO po) {
        if (po.getProjectId() != null) {
            return po.getProjectId();
        }
        var gitRepoId = po.getGitRepoId();
        return gitRepoId == null ? null : cache.resolveProjectId(ResourceType.GIT_REPO, gitRepoId);
    }

    public class SystemView {

        public RunnerPO require(Long id) {
            return RunnerRepo.this.require(ScopedRunnerStub.ofSystem(id));
        }

        public void check(Long id) {
            RunnerRepo.this.check(ScopedRunnerStub.ofSystem(id));
        }

    }

    public class ProjectView {

        public RunnerPO require(Long projectId, Long id) {
            return RunnerRepo.this.require(ScopedRunnerStub.ofProject(projectId, id));
        }

        public void check(Long projectId, Long id) {
            RunnerRepo.this.check(ScopedRunnerStub.ofProject(projectId, id));
        }
    }

    public class GitRepoView {

        public RunnerPO require(Long repoId, Long id) {
            return RunnerRepo.this.require(ScopedRunnerStub.ofGitRepo(repoId, id));
        }

        public void check(Long repoId, Long id) {
            RunnerRepo.this.check(ScopedRunnerStub.ofGitRepo(repoId, id));
        }
    }

}
