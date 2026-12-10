/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaPullRequest(
        @Nullable Long number,
        @Nullable String title,
        @Nullable String body,
        @Nullable GiteaPullRequestState state,
        @Nullable String htmlUrl,
        @Nullable Boolean draft,
        @Nullable Boolean mergeable,
        @Nullable Boolean merged,
        @Nullable String mergeCommitSha,
        @Nullable GiteaPullRequestEndpoint head,
        @Nullable GiteaPullRequestEndpoint base,
        @Nullable GiteaUser user,
        @Nullable List<GiteaUser> assignees,
        @Nullable GiteaUser mergedBy,
        @Nullable String createdAt,
        @Nullable String updatedAt,
        @Nullable String closedAt,
        @Nullable String mergedAt,
        @Nullable Long changedFiles,
        @Nullable Long additions,
        @Nullable Long deletions,

        @Nullable Boolean allowMaintainerEdit,
        @Nullable GiteaUser assignee,
        @Nullable Long comments,
        @Nullable Long contentVersion,
        @Nullable String diffUrl,
        @Nullable String dueDate,
        @Nullable Long id,
        @Nullable Boolean isLocked,
        @Nullable List<GiteaLabel> labels,
        @Nullable String mergeBase,
        @Nullable GiteaMilestone milestone,
        @Nullable String patchUrl,
        @Nullable Long pinOrder,
        @Nullable List<GiteaUser> requestedReviewers,
        @Nullable List<GiteaTeam> requestedReviewersTeams,
        @Nullable Long reviewComments,
        @Nullable String url
) {
}
