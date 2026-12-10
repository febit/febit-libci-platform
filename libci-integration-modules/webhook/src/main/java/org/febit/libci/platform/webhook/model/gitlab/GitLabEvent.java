/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitlab;

public sealed interface GitLabEvent
        permits GitLabPushEvent, GitLabMergeRequestEvent, GitLabNoteEvent {

    String objectKind();

    GitLabEventKind eventKind();

    GitLabEventProject project();

    GitLabEventUser sender();
}
