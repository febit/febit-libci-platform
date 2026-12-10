/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.operation;

import org.febit.lang.IEnumNameValued;

import org.febit.libci.platform.common.domain.auth.SubjectKind;

public enum ActorType implements IEnumNameValued {

    USER,
    BOT,
    EXTERNAL,
    SYSTEM,
    ANONYMOUS,
    ;

    public boolean isAccount() {
        return this == USER || this == BOT;
    }

    public static ActorType of(SubjectKind kind) {
        return switch (kind) {
            case USER -> USER;
            case BOT -> BOT;
            case EXTERNAL -> EXTERNAL;
            case RUNNER, RUNNER_JOB, INTERNAL, GIT_WEBHOOK -> SYSTEM;
        };
    }
}
