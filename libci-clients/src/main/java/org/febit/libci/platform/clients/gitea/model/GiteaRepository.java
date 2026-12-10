/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaRepository(
        Long id,
        String name,
        String fullName,
        String description,
        GiteaUser owner,
        Boolean empty,
        Boolean template,
        @JsonProperty("private")
        Boolean private_,
        Boolean fork,
        Boolean mirror,
        Boolean archived,
        String archivedAt,
        String defaultBranch,
        String language,
        String avatarUrl,
        Boolean hasIssues,
        Boolean hasWiki,
        Boolean hasPullRequests,
        Boolean hasActions,
        Boolean hasProjects,
        Boolean hasPackages,
        Boolean hasReleases,
        String htmlUrl,
        String cloneUrl,
        String sshUrl,
        // Unit is KB, not bytes
        Long size,
        Long starsCount,
        Long forksCount,
        Long watchersCount,
        Long openIssuesCount,
        String createdAt,
        String updatedAt,

        Boolean allowFastForwardOnlyMerge,
        Boolean allowManualMerge,
        Boolean allowMergeCommits,
        Boolean allowMergeUpdate,
        Boolean allowRebase,
        Boolean allowRebaseExplicit,
        Boolean allowRebaseUpdate,
        Boolean allowSquashMerge,
        Boolean autodetectManualMerge,
        Long branchCount,
        Boolean defaultAllowMaintainerEdit,
        Boolean defaultDeleteBranchAfterMerge,
        String defaultMergeStyle,
        String defaultTargetBranch,
        String defaultUpdateStyle,
        GiteaExternalTracker externalTracker,
        GiteaExternalWiki externalWiki,
        Boolean hasCode,
        Boolean ignoreWhitespaceConflicts,
        Boolean internal,
        GiteaInternalTracker internalTracker,
        String languagesUrl,
        List<String> licenses,
        String link,
        String mirrorInterval,
        String mirrorLastSyncAt,
        String mirrorUpdated,
        String objectFormatName,
        Long openPrCounter,
        String originalUrl,
        GiteaRepository parent,
        GiteaPermission permissions,
        String projectsMode,
        Long releaseCounter,
        GiteaRepoTransfer repoTransfer,
        List<String> topics,
        String url,
        String website
) {
}
