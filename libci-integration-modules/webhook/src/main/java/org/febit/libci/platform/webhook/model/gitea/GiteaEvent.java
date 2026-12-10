/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import org.jspecify.annotations.NonNull;

public sealed interface GiteaEvent
        permits GiteaCommitStatusEvent,
        GiteaForkEvent,
        GiteaIssueCommentEvent,
        GiteaIssueEvent,
        GiteaPackageEvent,
        GiteaPullRequestEvent,
        GiteaReleaseEvent,
        GiteaRepoCreateEvent,
        GiteaRepoDeleteEvent,
        GiteaRepoPushEvent,
        GiteaRepositoryEvent,
        GiteaWikiEvent,
        GiteaWorkflowJobEvent,
        GiteaWorkflowRunEvent {

    @NonNull
    GiteaEventKind eventKind();

    @NonNull
    GiteaRepository repository();

    @NonNull
    GiteaUser sender();
}
