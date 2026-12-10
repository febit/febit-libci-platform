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
public enum GiteaIssueCommentAction implements GiteaEventAction {

    CREATED("created"),
    EDITED("edited"),
    DELETED("deleted"),

    UNKNOWN("__UNKNOWN__"),
    ;

    @JsonValue
    private final String value;

    @JsonCreator
    public static GiteaIssueCommentAction from(String raw) {
        if (raw == null) {
            log.debug("[Webhook] issue comment action is missing, fallback to UNKNOWN");
            return UNKNOWN;
        }
        for (var action : values()) {
            if (action != UNKNOWN && action.value.equals(raw)) {
                return action;
            }
        }
        log.debug("[Webhook] unknown issue comment action={}, fallback to UNKNOWN", raw);
        return UNKNOWN;
    }
}
