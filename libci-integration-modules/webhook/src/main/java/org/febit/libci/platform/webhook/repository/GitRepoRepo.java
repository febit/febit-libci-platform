/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository;

import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.common.domain.ci.ProtectedRef;
import org.febit.libci.platform.common.git.RefMatcher;
import org.febit.libci.platform.webhook.model.RepoBinding;
import org.febit.libci.platform.webhook.repository.dao.CiSettingsDao;
import org.febit.libci.platform.webhook.repository.dao.GitRepoDao;

import org.jspecify.annotations.Nullable;

import java.util.List;

@Repository
@lombok.RequiredArgsConstructor
public class GitRepoRepo {

    private final GitRepoDao repoDao;
    private final CiSettingsDao ciSettingsDao;

    @Nullable
    public RepoBinding findBindingById(Long repoId) {
        return repoDao.findBindingById(repoId);
    }

    public boolean isProtectedRef(Long repoId, String ref) {
        List<ProtectedRef> rules = CiOption.REPO_PROTECTED_REFS.convert(
                ciSettingsDao.findValueByRepoKey(repoId, CiOption.REPO_PROTECTED_REFS)
        );
        return RefMatcher.matchesAnyRule(rules, ref);
    }
}
