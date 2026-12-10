/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.febit.lang.util.Maps;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.aware.GitCommitAware;
import org.febit.libci.platform.console.model.commit.GitCommitVO;
import org.febit.libci.platform.console.model.lite.GitCommitLiteVO;
import org.febit.libci.platform.console.repository.dao.GitCommitDao;
import org.febit.libci.platform.jmodel.po.GitCommitPO;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

@Service
public class GitCommitAssembler {

    private final LiteAssembler<GitCommitAware, CommitKey, GitCommitPO, GitCommitLiteVO> delegate;

    public GitCommitAssembler(GitCommitDao gitCommitDao) {
        this.delegate = LiteAssembler.<GitCommitAware, CommitKey, GitCommitPO, GitCommitLiteVO>builder()
                .idExtractor(GitCommitAssembler::keyOf)
                .liteSetter(GitCommitAware::setGitCommit)
                .lister(keys -> gitCommitDao.listByPairs(Maps.grouping(keys, CommitKey::repoId, CommitKey::sha)))
                .toLite(GitCommitLiteVO::of)
                .keyOf(po -> new CommitKey(po.getRepoId(), po.getSha()))
                .build();
    }

    private static @Nullable CommitKey keyOf(GitCommitAware aware) {
        var repoId = aware.getGitRepoId();
        var sha = aware.getCommitSha();
        if (repoId == null || sha == null) {
            return null;
        }
        return new CommitKey(repoId, sha);
    }

    public void fill(@Nullable GitCommitAware aware) {
        delegate.fill(aware);
    }

    public void fillAll(@Nullable Collection<? extends GitCommitAware> collection) {
        delegate.fillAll(collection);
    }

    public GitCommitVO vo(GitCommitPO po) {
        return GitCommitVO.of(po);
    }

    public List<GitCommitVO> vo(List<GitCommitPO> pos) {
        return Lists.collect(pos, GitCommitVO::of);
    }

    public GitCommitLiteVO liteVO(GitCommitPO po) {
        return GitCommitLiteVO.of(po);
    }

    public List<GitCommitLiteVO> liteVO(List<GitCommitPO> pos) {
        return Lists.collect(pos, GitCommitLiteVO::of);
    }

    public Page<GitCommitLiteVO> liteVO(Page<GitCommitPO> page) {
        return page.map(GitCommitLiteVO::of);
    }

    private record CommitKey(Long repoId, String sha) {
    }
}
