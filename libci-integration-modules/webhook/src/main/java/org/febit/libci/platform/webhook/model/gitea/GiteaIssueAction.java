/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@lombok.Getter
@lombok.RequiredArgsConstructor
public enum GiteaIssueAction implements GiteaEventAction {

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
    public static GiteaIssueAction from(String raw) {
        if (raw == null) {
            log.debug("[Webhook] issue action is missing, fallback to UNKNOWN");
            return UNKNOWN;
        }
        for (var action : values()) {
            if (action != UNKNOWN && action.value.equals(raw)) {
                return action;
            }
        }
        log.debug("[Webhook] unknown issue action={}, fallback to UNKNOWN", raw);
        return UNKNOWN;
    }
}
