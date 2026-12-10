/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.febit.lang.util.Maps;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.Map;

@Slf4j
@Getter
@RequiredArgsConstructor
public enum GitLabVisibility {

    PRIVATE("private"),
    INTERNAL("internal"),
    PUBLIC("public"),
    ;

    private static final Map<String, GitLabVisibility> MAPPING = Maps.mappingMultiKeys(
            values(),
            GitLabVisibility::name,
            GitLabVisibility::getValue
    );

    @JsonValue
    private final String value;

    @Nullable
    @JsonCreator
    public static GitLabVisibility from(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        var item = MAPPING.get(raw);
        if (item == null) {
            log.debug("[GitLab] unknown visibility={}", raw);
        }
        return item;
    }
}
