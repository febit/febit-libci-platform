/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.cdc;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.febit.lang.jackson.JacksonUtils;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CdcChange(
        String rule,
        Kind kind,
        String prefix,
        String fullKey,
        String namespace,
        String key,
        @Nullable String value,
        @Nullable String prevValue,
        Long leaseId,
        Long revision,
        Long capturedAt,
        Integer changeSetSize
) {

    public enum Kind {
        PUT, DELETE
    }

    @Nullable
    public static CdcChange parse(byte @Nullable [] body) {
        if (body == null || body.length == 0) {
            return null;
        }
        var text = new String(body, StandardCharsets.UTF_8);
        return JacksonUtils.parse(text, CdcChange.class);
    }

    @JsonIgnore
    public boolean isDelete() {
        return kind == Kind.DELETE;
    }
}
