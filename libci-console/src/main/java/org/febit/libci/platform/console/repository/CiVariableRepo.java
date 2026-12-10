/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.boot.util.Errors;
import org.febit.common.jooq.SearchForm;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.ResourceType;
import org.febit.libci.platform.common.domain.ci.CiVariableScope;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.model.activity.data.VariableCreatedData;
import org.febit.libci.platform.console.model.activity.data.VariableDeletedData;
import org.febit.libci.platform.console.model.activity.data.VariableUpdatedData;
import org.febit.libci.platform.console.model.audit.data.SystemVariableCreatedData;
import org.febit.libci.platform.console.model.audit.data.SystemVariableDeletedData;
import org.febit.libci.platform.console.model.audit.data.SystemVariableUpdatedData;
import org.febit.libci.platform.console.model.ci.CiVariableFilter;
import org.febit.libci.platform.console.model.ci.CiVariableUpsertForm;
import org.febit.libci.platform.console.repository.dao.CiVariableDao;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.console.util.CiVariableValuePolicy;
import org.febit.libci.platform.jmodel.po.CiVariablePO;

import lombok.experimental.Accessors;
import org.jspecify.annotations.Nullable;

import java.util.List;

@Repository
@Accessors(fluent = true)
@lombok.RequiredArgsConstructor
public class CiVariableRepo {

    private final AppAuth auth;
    private final CiVariableDao dao;
    private final StoredValueCipher cipher;
    private final AuthingCache cache;
    private final Activities activities;
    private final Audits audits;
    private final ArchivedGuard guard;
    @lombok.Getter
    private final SystemView systemView = new SystemView();
    @lombok.Getter
    private final ProjectView projectView = new ProjectView();
    @lombok.Getter
    private final GitRepoView gitRepoView = new GitRepoView();

    public static String normalizeNamespace(@Nullable String namespace) {
        return CiVariableValuePolicy.normalizeNamespace(namespace);
    }

    public List<CiVariablePO> list(SearchForm form) {
        return dao.listBy(form);
    }

    public long countBy(CiVariableFilter form) {
        return dao.countBy(form);
    }

    public Page<CiVariablePO> search(Pagination page, CiVariableFilter form) {
        return dao.page(page, form);
    }

    @Transactional(rollbackFor = Exception.class)
    public void upsert(
            @Nullable CiVariablePO existing, VariableTarget target, CiVariableUpsertForm form
    ) {
        if (existing == null) {
            var po = new CiVariablePO();
            po.setScope(target.scope());
            po.setProjectId(target.projectId());
            po.setGitRepoId(target.repoId());
            po.setKey(target.key());
            po.setNamespace(target.namespace());
            CiVariableValuePolicy.applyMutable(cipher, po, form, true);

            po.created(auth);
            dao.insert(po);

            publishCreated(po, target, form);
            return;
        }

        CiVariableValuePolicy.applyMutable(cipher, existing, form, false);
        existing.updated(auth);
        dao.update(existing);

        publishUpdated(existing, target);
    }

    private void publishCreated(CiVariablePO po, VariableTarget target, CiVariableUpsertForm form) {
        var masked = Boolean.TRUE.equals(form.getIsMasked());
        if (target.projectId() != null) {
            activities.publish(VariableCreatedData.builder()
                    .key(target.key())
                    .scope(target.scope())
                    .masked(masked)
                    .toEvent(target.projectId(), ObjectRef.of(po))
            );
        } else if (target.scope() == CiVariableScope.SYSTEM) {
            audits.publish(SystemVariableCreatedData.builder()
                    .key(target.key())
                    .masked(masked)
                    .toEvent(ObjectRef.of(po))
            );
        }
    }

    private void publishUpdated(CiVariablePO po, VariableTarget target) {
        if (target.projectId() != null) {
            activities.publish(VariableUpdatedData.builder()
                    .key(target.key())
                    .scope(target.scope())
                    .masked(Boolean.TRUE.equals(po.getMasked()))
                    .toEvent(target.projectId(), ObjectRef.of(po))
            );
        } else if (target.scope() == CiVariableScope.SYSTEM) {
            audits.publish(SystemVariableUpdatedData.builder()
                    .key(target.key())
                    .masked(Boolean.TRUE.equals(po.getMasked()))
                    .toEvent(ObjectRef.of(po))
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(CiVariablePO po, CiVariableUpsertForm form) {
        CiVariableValuePolicy.applyMutable(cipher, po, form, false);
        po.updated(auth);
        dao.update(po);
        if (po.getScope() == CiVariableScope.SYSTEM) {
            audits.publish(SystemVariableUpdatedData.builder()
                    .key(po.getKey())
                    .masked(Boolean.TRUE.equals(po.getMasked()))
                    .toEvent(ObjectRef.of(po))
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(CiVariablePO po) {
        if (po.getProjectId() != null) {
            activities.publish(VariableDeletedData.builder()
                    .key(po.getKey())
                    .scope(po.getScope())
                    .toEvent(po.getProjectId(), ObjectRef.of(po))
            );
        } else if (po.getScope() == CiVariableScope.SYSTEM) {
            audits.publish(SystemVariableDeletedData.builder()
                    .key(po.getKey())
                    .toEvent(ObjectRef.of(po))
            );
        }
        dao.deleteById(po.getId(), auth);
    }

    public record VariableTarget(
            CiVariableScope scope,
            @Nullable Long projectId,
            @Nullable Long repoId,
            String key,
            String namespace
    ) {

        static VariableTarget system(String key, String namespace) {
            return new VariableTarget(CiVariableScope.SYSTEM, null, null, key, namespace);
        }

        static VariableTarget project(Long projectId, String key, String namespace) {
            return new VariableTarget(CiVariableScope.PROJECT, projectId, null, key, namespace);
        }

        static VariableTarget repo(Long projectId, Long repoId, String key, String namespace) {
            return new VariableTarget(CiVariableScope.GIT_REPO, projectId, repoId, key, namespace);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void upsertSystem(CiVariableUpsertForm form) {
        var namespace = normalizeNamespace(form.getNamespace());
        var existing = dao.findBySystem(form.getKey(), namespace);
        upsert(existing, VariableTarget.system(form.getKey(), namespace), form);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateSystem(String key, String namespace, CiVariableUpsertForm form) {
        update(systemView().require(key, namespace), form);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteSystem(String key, String namespace) {
        delete(systemView().require(key, namespace));
    }

    @Transactional(rollbackFor = Exception.class)
    public void upsertProject(Long projectId, CiVariableUpsertForm form) {
        guard.requireProjectActive(projectId);
        var namespace = normalizeNamespace(form.getNamespace());
        var existing = dao.findByProject(projectId, form.getKey(), namespace);
        upsert(existing, VariableTarget.project(projectId, form.getKey(), namespace), form);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateProject(Long projectId, String key, String namespace, CiVariableUpsertForm form) {
        guard.requireProjectActive(projectId);
        update(projectView().require(projectId, key, namespace), form);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteProject(Long projectId, String key, String namespace) {
        guard.requireProjectActive(projectId);
        delete(projectView().require(projectId, key, namespace));
    }

    @Transactional(rollbackFor = Exception.class)
    public void upsertRepo(Long repoId, CiVariableUpsertForm form) {
        guard.requireRepoActive(repoId);
        var namespace = normalizeNamespace(form.getNamespace());
        var projectId = cache.resolveProjectId(ResourceType.GIT_REPO, repoId);
        Errors.NOT_FOUND.whenNull(projectId, "Project for repo not found: {0}", repoId);
        assert projectId != null;
        var existing = dao.findByRepo(repoId, form.getKey(), namespace);
        upsert(existing, VariableTarget.repo(projectId, repoId, form.getKey(), namespace), form);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateRepo(Long repoId, String key, String namespace, CiVariableUpsertForm form) {
        guard.requireRepoActive(repoId);
        update(gitRepoView().require(repoId, key, namespace), form);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteRepo(Long repoId, String key, String namespace) {
        guard.requireRepoActive(repoId);
        delete(gitRepoView().require(repoId, key, namespace));
    }

    public class SystemView {

        public CiVariablePO require(String key, String namespace) {
            var lookupNamespace = normalizeNamespace(namespace);
            var po = dao.findBySystem(key, lookupNamespace);
            Errors.NOT_FOUND.whenNull(po, "System ci-variable not found: {0} / {1}", key, lookupNamespace);
            assert po != null;
            return po;
        }
    }

    public class ProjectView {

        public CiVariablePO require(Long projectId, String key, String namespace) {
            var normalizedNamespace = normalizeNamespace(namespace);
            var po = dao.findByProject(projectId, key, normalizedNamespace);
            Errors.NOT_FOUND.whenNull(po,
                    "Ci-variable {0} / {1} under project {2} not found", key, normalizedNamespace, projectId);
            assert po != null;
            return po;
        }
    }

    public class GitRepoView {

        public CiVariablePO require(Long repoId, String key, String namespace) {
            var lookupNamespace = normalizeNamespace(namespace);
            var po = dao.findByRepo(repoId, key, lookupNamespace);
            Errors.NOT_FOUND.whenNull(po, "Ci-variable {0} / {1} under git-repo {2} not found", key, lookupNamespace, repoId);
            assert po != null;
            return po;
        }
    }
}
