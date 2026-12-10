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
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.ResourceType;
import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.common.domain.ci.ProtectedRef;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.model.activity.data.SettingChangedData;
import org.febit.libci.platform.console.model.ci.CiSettingsFilter;
import org.febit.libci.platform.console.repository.dao.CiSettingsDao;
import org.febit.libci.platform.console.repository.dao.GitRepoDao;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.jmodel.po.CiSettingsPO;

import lombok.experimental.Accessors;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Repository
@lombok.RequiredArgsConstructor
@Accessors(fluent = true)
public class CiSettingsRepo {

    private final AuthingCache cache;

    private final CiSettingsDao dao;
    private final GitRepoDao gitRepoDao;
    private final ArchivedGuard guard;

    private final Activities activities;

    @lombok.Getter
    private final ValueAccessor values = new ValueAccessor();

    private static String describeProtectedRule(Object item) {
        if (item instanceof ProtectedRef ref) {
            return ref.getPattern();
        }
        if (item instanceof Map<?, ?> map) {
            var pattern = map.get("pattern");
            return pattern != null ? String.valueOf(pattern) : String.valueOf(item);
        }
        return String.valueOf(item);
    }

    public CiSettingsPO require(Long repoId, CiOption key) {
        var po = dao.findByRepoKey(repoId, key);
        Errors.NOT_FOUND.whenNull(po, "Ci-setting not found: {0} / {1}", repoId, key);
        assert po != null;
        return po;
    }

    public List<CiSettingsPO> list(CiSettingsFilter form) {
        return dao.listBy(form);
    }

    public Page<CiSettingsPO> search(Pagination page, CiSettingsFilter form) {
        return dao.page(page, form);
    }

    @Transactional(rollbackFor = Exception.class)
    public void upsert(
            Long repoId,
            CiOption key,
            Object rawValue,
            AppAuth operator
    ) {
        guard.requireRepoActive(repoId);
        var value = key.convertAndValidate(rawValue);
        var projectId = cache.resolveProjectId(ResourceType.GIT_REPO, repoId);
        Errors.NOT_FOUND.whenNull(projectId, "Project for repo not found: {0}", repoId);
        assert projectId != null;
        var existing = dao.findByRepoKey(repoId, key);
        var fromValue = existing == null ? null : existing.getValue();
        var po = new CiSettingsPO();
        po.setGitRepoId(repoId);
        po.setProjectId(projectId);
        po.setKey(key);
        po.setValue(value);
        po.created(operator);
        dao.upsert(po, operator);
        if (!Objects.equals(fromValue, value)) {
            activities.publish(SettingChangedData.builder()
                    .scope(ResourceType.GIT_REPO.name())
                    .category("config")
                    .setting(key.name())
                    .from(describe(key, fromValue))
                    .to(describe(key, value))
                    .toEvent(projectId, ObjectRef.of(repoId, gitRepoDao.findNameById(repoId)))
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long repoId, CiOption key) {
        guard.requireRepoActive(repoId);
        var po = dao.findByRepoKey(repoId, key);
        Errors.NOT_FOUND.whenNull(po, "Ci-setting not found: {0} / {1}", repoId, key);
        assert po != null;
        var projectId = cache.resolveProjectId(ResourceType.GIT_REPO, repoId);
        var fromValue = po.getValue();
        dao.deleteByRepoKey(repoId, key);
        if (projectId != null) {
            activities.publish(SettingChangedData.builder()
                    .scope(ResourceType.GIT_REPO.name())
                    .category("config")
                    .setting(key.name())
                    .from(describe(key, fromValue))
                    .to(null)
                    .toEvent(projectId, ObjectRef.of(repoId, gitRepoDao.findNameById(repoId)))
            );
        }
    }

    @Nullable
    private String describe(CiOption key, Object value) {
        if (value == null) {
            return null;
        }
        if (key == CiOption.REPO_PROTECTED_REFS && value instanceof List<?> list) {
            return list.stream()
                    .map(CiSettingsRepo::describeProtectedRule)
                    .collect(Collectors.joining(", ", "[", "]"));
        }
        return String.valueOf(value);
    }

    public class ValueAccessor {

        private <T> T value(Long repoId, CiOption key) {
            return key.convert(dao.findValueByRepoKey(repoId, key));
        }

        public String configPath(Long repoId) {
            return value(repoId, CiOption.REPO_CONFIG_PATH);
        }

    }
}
