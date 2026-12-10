/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.auth;

import org.febit.libci.platform.common.domain.auth.SubjectKind;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Set;

@UtilityClass
public class PermissionCodes {

    public static final String ANY_PREFIX = Permissions.MODULE + ':' + Permissions.ANY + ':';

    public static final String BASIC_USER = ANY_PREFIX + Permissions.BASIC;
    public static final String ADMIN = ANY_PREFIX + Permissions.ADMIN;
    public static final String MAINTENANCE = ANY_PREFIX + Permissions.MAINTENANCE;

    public static final String RUNNER = ANY_PREFIX + Permissions.RUNNER;
    public static final String RUNNER_JOB = ANY_PREFIX + Permissions.RUNNER_JOB;
    public static final String INTERNAL = ANY_PREFIX + Permissions.INTERNAL;
    public static final String GIT_WEBHOOK = ANY_PREFIX + Permissions.GIT_WEBHOOK;

    /**
     * Workload-only codes name a channel, not a privilege: no account subject, admin included, can reach them.
     */
    public static final Set<String> WORKLOAD_CODES = Set.of(RUNNER, RUNNER_JOB, INTERNAL, GIT_WEBHOOK);

    public static List<String> accountVisible(Collection<String> codes) {
        return codes.stream()
                .filter(code -> !WORKLOAD_CODES.contains(code))
                .sorted()
                .toList();
    }

    public static @Nullable String implicitOf(SubjectKind kind) {
        return switch (kind) {
            case RUNNER_JOB -> RUNNER_JOB;
            case RUNNER -> RUNNER;
            case INTERNAL -> INTERNAL;
            case GIT_WEBHOOK -> GIT_WEBHOOK;
            case USER, BOT, EXTERNAL -> null;
        };
    }
}
