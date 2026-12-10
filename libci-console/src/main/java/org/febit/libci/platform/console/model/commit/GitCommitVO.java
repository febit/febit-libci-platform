/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.commit;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.git.CommitStats;
import org.febit.libci.platform.jmodel.po.GitCommitPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "title",
})
public class GitCommitVO {

    private Long id;
    private Long repoId;
    private String sha;
    private String shortSha;
    private String title;
    private String message;
    @Nullable
    private String authorName;
    @Nullable
    private String authorEmail;
    @Nullable
    private Instant authoredAt;
    @Nullable
    private String committerName;
    @Nullable
    private String committerEmail;
    @Nullable
    private Instant committedAt;
    @Nullable
    private CommitStats stats;
    private Instant createdAt;

    public static GitCommitVO of(GitCommitPO po) {
        var vo = new GitCommitVO();
        vo.setId(po.getId());
        vo.setRepoId(po.getRepoId());
        vo.setSha(po.getSha());
        vo.setShortSha(po.getShortSha());
        vo.setTitle(po.getTitle());
        vo.setMessage(po.getMessage());
        vo.setAuthorName(po.getAuthorName());
        vo.setAuthorEmail(po.getAuthorEmail());
        vo.setAuthoredAt(po.getAuthoredAt());
        vo.setCommitterName(po.getCommitterName());
        vo.setCommitterEmail(po.getCommitterEmail());
        vo.setCommittedAt(po.getCommittedAt());
        vo.setStats(po.getStats());
        vo.setCreatedAt(po.getCreatedAt());
        return vo;
    }
}
