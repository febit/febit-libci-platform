/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import org.febit.lang.util.Maps;

import lombok.experimental.Accessors;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

@lombok.Getter
@Accessors(fluent = true)
@lombok.RequiredArgsConstructor
public enum GiteaEventKind {

    PUSH("push", GiteaRepoPushEvent.class),
    CREATE("create", GiteaRepoCreateEvent.class),
    DELETE("delete", GiteaRepoDeleteEvent.class),
    PULL_REQUEST("pull_request", GiteaPullRequestEvent.class),
    RELEASE("release", GiteaReleaseEvent.class),
    STATUS("status", GiteaCommitStatusEvent.class),
    WORKFLOW_RUN("workflow_run", GiteaWorkflowRunEvent.class),
    WORKFLOW_JOB("workflow_job", GiteaWorkflowJobEvent.class),
    FORK("fork", GiteaForkEvent.class),
    REPOSITORY("repository", GiteaRepositoryEvent.class),
    ISSUES("issues", GiteaIssueEvent.class),
    ISSUE_COMMENT("issue_comment", GiteaIssueCommentEvent.class),
    WIKI("wiki", GiteaWikiEvent.class),
    PACKAGE("package", GiteaPackageEvent.class),
    PING("ping", Object.class),
    UNKNOWN("__UNKNOWN__", Object.class);

    private static final List<String> PULL_REQUEST_SUBTYPES = List.of(
            "pull_request_assign",
            "pull_request_label",
            "pull_request_milestone",
            "pull_request_sync",
            "pull_request_review_request",
            "pull_request_review_approved",
            "pull_request_review_rejected",
            "pull_request_review_comment",
            "pull_request_review"
    );

    private static final Map<String, GiteaEventKind> MAPPING = buildMapping();

    private final String value;
    @NonNull
    private final Class<?> payloadType;

    private static Map<String, GiteaEventKind> buildMapping() {
        var map = Maps.mappingMultiKeys(values(), GiteaEventKind::value, GiteaEventKind::name);
        map.putAll(Maps.compute(PULL_REQUEST_SUBTYPES, sub -> PULL_REQUEST));
        return map;
    }

    @NonNull
    public static GiteaEventKind from(@Nullable String header) {
        return MAPPING.getOrDefault(header, UNKNOWN);
    }

}
