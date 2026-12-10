/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import org.febit.lang.Valued;

public sealed interface GiteaEventAction extends Valued<String>
        permits GiteaIssueAction,
        GiteaIssueCommentAction,
        GiteaPackageAction,
        GiteaPullRequestAction,
        GiteaReleaseAction,
        GiteaRepoAction,
        GiteaWikiAction {
}
