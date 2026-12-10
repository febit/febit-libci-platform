/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.git.GitDataSource;
import org.febit.libci.platform.console.model.commit.GitCommitFilter;
import org.febit.libci.platform.console.model.commit.GitCommitQueryForm;
import org.febit.libci.platform.console.repository.GitCommitRepo;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.jmodel.po.GitCommitPO;

@Service
@lombok.RequiredArgsConstructor
public class GitCommitService {

    private final GitRepoRepo repoRepo;
    private final GitCommitRepo commitRepo;
    private final RemoteRepoReadService remoteReadService;

    public Page<GitCommitPO> search(Long repoId, GitCommitQueryForm form, Pagination page) {
        if (form.getSource() == GitDataSource.REMOTE) {
            return remoteReadService.listCommits(repoId, form.getRef(), page);
        }
        repoRepo.require(repoId);
        var filter = new GitCommitFilter();
        filter.setRepoId(repoId);
        return commitRepo.search(page, filter);
    }
}
