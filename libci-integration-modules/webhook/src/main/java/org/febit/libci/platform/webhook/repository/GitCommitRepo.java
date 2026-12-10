/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.domain.git.CommitStats;
import org.febit.libci.platform.common.domain.git.event.Commit;
import org.febit.libci.platform.common.git.GitShas;
import org.febit.libci.platform.common.util.Texts;
import org.febit.libci.platform.jmodel.po.GitCommitPO;
import org.febit.libci.platform.webhook.repository.dao.GitCommitDao;

import static org.febit.lang.util.Defaults.nvl;

@Repository
@lombok.RequiredArgsConstructor
public class GitCommitRepo {

    private final GitCommitDao dao;

    private static CommitStats toStats(Commit c) {
        var files = (c.added() == null ? 0 : c.added().size())
                + (c.removed() == null ? 0 : c.removed().size())
                + (c.modified() == null ? 0 : c.modified().size());
        var stats = new CommitStats();
        stats.setFiles(files);
        return stats;
    }

    @Transactional(rollbackFor = Exception.class)
    public void upsert(Long repoId, Commit c) {
        var po = toPO(repoId, c);
        dao.upsert(po);
    }

    private GitCommitPO toPO(Long repoId, Commit c) {
        var sha = c.id();
        var committer = nvl(c.committer(), c.author());
        var po = new GitCommitPO();
        po.setRepoId(repoId);
        po.setSha(sha);
        po.setShortSha(GitShas.shortSha(sha));
        po.setTitle(Texts.firstLine(c.message()));
        po.setMessage(c.message());
        if (committer != null) {
            po.setAuthorName(committer.name());
            po.setAuthorEmail(committer.email());
        }
        po.setAuthoredAt(c.timestamp());
        if (committer != null) {
            po.setCommitterName(committer.name());
            po.setCommitterEmail(committer.email());
        }
        po.setCommittedAt(c.timestamp());
        po.setStats(toStats(c));
        return po;
    }
}
