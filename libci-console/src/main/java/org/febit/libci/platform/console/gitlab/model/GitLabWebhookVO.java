/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.model;

import org.febit.libci.platform.clients.gitlab.model.GitLabHook;

/*
 * Never carries the webhook secret: GitLab does not return it and it must not leave the backend.
 */
@lombok.Getter
@lombok.Setter
public class GitLabWebhookVO {

    private Long id;
    private String url;
    private String name;
    private Boolean pushEvents;
    private Boolean tagPushEvents;
    private Boolean mergeRequestsEvents;
    private Boolean noteEvents;

    public static GitLabWebhookVO of(GitLabHook webhook) {
        var vo = new GitLabWebhookVO();
        vo.setId(webhook.id());
        vo.setUrl(webhook.url());
        vo.setName(webhook.name());
        vo.setPushEvents(webhook.pushEvents());
        vo.setTagPushEvents(webhook.tagPushEvents());
        vo.setMergeRequestsEvents(webhook.mergeRequestsEvents());
        vo.setNoteEvents(webhook.noteEvents());
        return vo;
    }
}
