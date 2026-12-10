/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git.event;

import org.febit.lang.IEnumNameValued;
import org.febit.lang.util.Maps;

import lombok.experimental.Accessors;
import org.jspecify.annotations.Nullable;

import java.util.Map;

@lombok.Getter
@Accessors(fluent = true)
@lombok.RequiredArgsConstructor
public enum GitEventDecision implements IEnumNameValued {

    OK("ok", false),
    DISABLED("disabled", false),
    IGNORED("ignored", false),
    FILTERED("filtered", false),

    TOKEN_STALE("token-stale", true),
    BOUND_MISMATCH("bound-mismatch", true),
    INVALID("invalid", true),
    FAILED("failed", true);

    private static final Map<String, GitEventDecision> MAPPING = Maps.mappingMultiKeys(
            values(),
            GitEventDecision::name,
            GitEventDecision::value,
            d -> d.name().toLowerCase()
    );

    private final String value;
    private final boolean failure;

    @Nullable
    public static GitEventDecision of(@Nullable String s) {
        return MAPPING.get(s);
    }
}
