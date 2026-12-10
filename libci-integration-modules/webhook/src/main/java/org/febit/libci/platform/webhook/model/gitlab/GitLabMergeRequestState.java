/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitlab;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import org.febit.libci.platform.common.domain.git.event.MergeRequestState;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Slf4j
public enum GitLabMergeRequestState {

    OPENED("opened"),
    CLOSED("closed"),
    MERGED("merged"),
    UNKNOWN("__UNKNOWN__"),
    ;

    @JsonValue
    private final String value;

    GitLabMergeRequestState(String value) {
        this.value = value;
    }

    @JsonCreator
    public static GitLabMergeRequestState from(@Nullable String raw) {
        if (raw == null) {
            log.debug("[Webhook] GitLab merge request state is missing, fallback to UNKNOWN");
            return UNKNOWN;
        }
        for (var state : values()) {
            if (state != UNKNOWN && state.value.equals(raw)) {
                return state;
            }
        }
        log.debug("[Webhook] unknown GitLab merge request state={}, fallback to UNKNOWN", raw);
        return UNKNOWN;
    }

    public @Nullable MergeRequestState toMergeRequestState() {
        return switch (this) {
            case OPENED -> MergeRequestState.OPEN;
            case CLOSED -> MergeRequestState.CLOSED;
            case MERGED -> MergeRequestState.MERGED;
            case UNKNOWN -> null;
        };
    }
}
