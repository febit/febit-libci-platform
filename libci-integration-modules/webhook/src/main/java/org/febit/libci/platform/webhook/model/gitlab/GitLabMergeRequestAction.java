/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitlab;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import org.febit.libci.platform.common.domain.git.event.GitEventKind;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Slf4j
public enum GitLabMergeRequestAction {

    OPEN("open"),
    CLOSE("close"),
    REOPEN("reopen"),
    UPDATE("update"),
    APPROVED("approved"),
    UNAPPROVED("unapproved"),
    APPROVAL("approval"),
    UNAPPROVAL("unapproval"),
    MERGE("merge"),
    UNKNOWN("__UNKNOWN__"),
    ;

    @JsonValue
    private final String value;

    GitLabMergeRequestAction(String value) {
        this.value = value;
    }

    @JsonCreator
    public static GitLabMergeRequestAction from(@Nullable String raw) {
        if (raw == null) {
            log.debug("[Webhook] GitLab merge request action is missing, fallback to UNKNOWN");
            return UNKNOWN;
        }
        for (var action : values()) {
            if (action != UNKNOWN && action.value.equals(raw)) {
                return action;
            }
        }
        log.debug("[Webhook] unknown GitLab merge request action={}, fallback to UNKNOWN", raw);
        return UNKNOWN;
    }

    public @Nullable GitEventKind toEventKind() {
        return switch (this) {
            case OPEN -> GitEventKind.MERGE_REQUEST_OPENED;
            case UPDATE -> GitEventKind.MERGE_REQUEST_UPDATED;
            case MERGE -> GitEventKind.MERGE_REQUEST_MERGED;
            case CLOSE, REOPEN, APPROVED, UNAPPROVED, APPROVAL, UNAPPROVAL, UNKNOWN -> null;
        };
    }
}
