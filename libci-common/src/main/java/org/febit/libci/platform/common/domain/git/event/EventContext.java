/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;

import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
@JsonIgnoreProperties(ignoreUnknown = true)
public record EventContext(
        @NonNull
        @lombok.NonNull
        UUID traceId,

        @Nullable String deliveryId,
        @Nullable String originalKind,
        @lombok.NonNull @NonNull String version,
        @lombok.NonNull @NonNull GitInstanceKind provider,
        @lombok.NonNull @NonNull Repository repository,
        @Nullable Long webhookId,
        @Nullable Long projectId,
        @lombok.NonNull @NonNull EventActor sender,
        @lombok.NonNull @NonNull GitEventKind action,

        @NonNull
        @lombok.NonNull
        @JsonProperty("protected")
        Boolean protectedContext
) {

    public static final String V1 = "1.0";

    public static UUID traceId(@Nullable String deliveryId, @NonNull GitEventKind action) {
        if (deliveryId == null) {
            return UUID.randomUUID();
        }
        var rawName = deliveryId + "|" + action.getValue();
        return UUID.nameUUIDFromBytes(rawName.getBytes(StandardCharsets.UTF_8));
    }

    public static boolean protectedContextOf(@NonNull GitEventKind action, boolean repoProtected) {
        return switch (action) {
            case PUSH, TAG_CREATED, TAG_REMOVED -> repoProtected;
            case MERGE_REQUEST_OPENED, MERGE_REQUEST_UPDATED, MERGE_REQUEST_MERGED, COMMAND -> false;
        };
    }
}
