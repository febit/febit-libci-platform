/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import org.febit.libci.platform.common.domain.git.event.GitEventKind;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Slf4j
@lombok.Getter
@lombok.RequiredArgsConstructor
public enum GiteaPullRequestAction implements GiteaEventAction {

    OPENED("opened"),
    CLOSED("closed"),
    REOPENED("reopened"),
    EDITED("edited"),
    DELETED("deleted"),
    ASSIGNED("assigned"),
    UNASSIGNED("unassigned"),
    LABEL_UPDATED("label_updated"),
    LABEL_CLEARED("label_cleared"),
    SYNCHRONIZED("synchronized"),
    MILESTONED("milestoned"),
    DEMILESTONED("demilestoned"),
    REVIEWED("reviewed"),
    REVIEW_REQUESTED("review_requested"),
    REVIEW_REQUEST_REMOVED("review_request_removed"),

    UNKNOWN("__UNKNOWN__"),
    ;

    @JsonValue
    private final String value;

    @JsonCreator
    public static GiteaPullRequestAction from(String raw) {
        if (raw == null) {
            log.debug("[Webhook] pull_request action is missing, fallback to UNKNOWN");
            return UNKNOWN;
        }
        for (var action : values()) {
            if (action != UNKNOWN && action.value.equals(raw)) {
                return action;
            }
        }
        log.debug("[Webhook] unknown pull_request action={}, fallback to UNKNOWN", raw);
        return UNKNOWN;
    }

    public @Nullable GitEventKind toEventKind(GiteaPullRequest pr) {
        return switch (this) {
            case OPENED -> GitEventKind.MERGE_REQUEST_OPENED;
            case EDITED, SYNCHRONIZED -> GitEventKind.MERGE_REQUEST_UPDATED;
            case CLOSED -> pr.isMerged() ? GitEventKind.MERGE_REQUEST_MERGED : null;
            case REOPENED, DELETED, ASSIGNED, UNASSIGNED, LABEL_UPDATED, LABEL_CLEARED,
                 MILESTONED, DEMILESTONED, REVIEWED, REVIEW_REQUESTED, REVIEW_REQUEST_REMOVED, UNKNOWN -> null;
        };
    }
}
