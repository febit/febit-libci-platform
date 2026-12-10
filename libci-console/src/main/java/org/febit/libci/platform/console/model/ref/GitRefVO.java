/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ref;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.git.GitRefKind;
import org.febit.libci.platform.console.model.aware.GitCommitAware;
import org.febit.libci.platform.console.model.lite.GitCommitLiteVO;
import org.febit.libci.platform.jmodel.po.GitRefPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "kind",
        "name",
        "commitSha",
        "commitTitle",
        "committedAt",
        "lastSeenAt",
})
public class GitRefVO implements GitCommitAware {

    private Long id;
    private Long repoId;
    private Long projectId;
    private GitRefKind kind;
    private String name;
    @Nullable
    private String commitSha;
    @Nullable
    private String commitTitle;
    @Nullable
    private Instant committedAt;
    @Nullable
    private Instant lastSeenAt;
    @Nullable
    private Instant createdAt;
    @Nullable
    private Instant updatedAt;
    @Nullable
    private GitCommitLiteVO commit;

    public static GitRefVO of(GitRefPO po) {
        var vo = new GitRefVO();
        vo.setId(po.getId());
        vo.setRepoId(po.getRepoId());
        vo.setProjectId(po.getProjectId());
        vo.setKind(po.getKind());
        vo.setName(po.getName());
        vo.setCommitSha(po.getCommitSha());
        vo.setCommitTitle(po.getCommitTitle());
        vo.setCommittedAt(po.getCommittedAt());
        vo.setLastSeenAt(po.getLastSeenAt());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        return vo;
    }

    @JsonIgnore
    @Override
    public @Nullable Long getGitRepoId() {
        return repoId;
    }

    @Override
    public @Nullable String getCommitSha() {
        return commitSha;
    }

    @Override
    public void setGitCommit(@Nullable GitCommitLiteVO gitCommit) {
        this.commit = gitCommit;
    }
}
