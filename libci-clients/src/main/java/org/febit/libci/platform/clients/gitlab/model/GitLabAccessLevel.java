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

/** GitLab project/group access levels; the numeric value is the wire value used by GitLab API. */
@Slf4j
@Getter
@RequiredArgsConstructor
public enum GitLabAccessLevel {

    NO_ACCESS(0),
    MINIMAL_ACCESS(5),
    GUEST(10),
    REPORTER(20),
    DEVELOPER(30),
    MAINTAINER(40),
    OWNER(50),
    ;

    private static final Map<Integer, GitLabAccessLevel> MAPPING =
            Maps.mappingMultiKeys(values(), GitLabAccessLevel::getValue);

    @JsonValue
    private final int value;

    public boolean atLeast(GitLabAccessLevel required) {
        return value >= required.value;
    }

    @Nullable
    @JsonCreator
    public static GitLabAccessLevel from(@Nullable Integer raw) {
        if (raw == null) {
            return null;
        }
        var item = MAPPING.get(raw);
        if (item == null) {
            log.debug("[GitLab] unknown access level={}", raw);
        }
        return item;
    }
}
