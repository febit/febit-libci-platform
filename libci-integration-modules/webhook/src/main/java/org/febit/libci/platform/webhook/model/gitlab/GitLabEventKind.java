/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitlab;

import org.jspecify.annotations.Nullable;

public enum GitLabEventKind {

    PUSH("Push Hook", "push", GitLabPushEvent.class),
    TAG_PUSH("Tag Push Hook", "tag_push", GitLabPushEvent.class),
    MERGE_REQUEST("Merge Request Hook", "merge_request", GitLabMergeRequestEvent.class),
    NOTE("Note Hook", "note", GitLabNoteEvent.class),
    UNKNOWN(null, null, Object.class),
    ;

    private final @Nullable String header;
    private final @Nullable String objectKind;
    private final Class<?> payloadType;

    GitLabEventKind(@Nullable String header, @Nullable String objectKind, Class<?> payloadType) {
        this.header = header;
        this.objectKind = objectKind;
        this.payloadType = payloadType;
    }

    public @Nullable String header() {
        return header;
    }

    public @Nullable String objectKind() {
        return objectKind;
    }

    public Class<?> payloadType() {
        return payloadType;
    }

    public static GitLabEventKind from(@Nullable String header) {
        for (var kind : values()) {
            if (kind.header != null && kind.header.equals(header)) {
                return kind;
            }
        }
        return UNKNOWN;
    }
}
