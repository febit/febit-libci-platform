/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitlab;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Slf4j
public enum GitLabNoteableType {

    COMMIT("Commit"),
    MERGE_REQUEST("MergeRequest"),
    ISSUE("Issue"),
    SNIPPET("Snippet"),
    UNKNOWN("__UNKNOWN__"),
    ;

    @JsonValue
    private final String value;

    GitLabNoteableType(String value) {
        this.value = value;
    }

    @JsonCreator
    public static GitLabNoteableType from(@Nullable String raw) {
        if (raw == null) {
            log.debug("[Webhook] GitLab noteable_type is missing, fallback to UNKNOWN");
            return UNKNOWN;
        }
        for (var type : values()) {
            if (type == UNKNOWN) {
                continue;
            }
            if (type.value.equals(raw) || type.name().equalsIgnoreCase(raw)) {
                return type;
            }
        }
        log.debug("[Webhook] unknown GitLab noteable_type={}, fallback to UNKNOWN", raw);
        return UNKNOWN;
    }
}
