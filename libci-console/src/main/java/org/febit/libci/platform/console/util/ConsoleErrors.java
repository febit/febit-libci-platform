/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.util;

import org.febit.boot.util.IErrors;

/**
 * The frontend matches codes by literal name, so codes must stay distinct from framework and other modules.
 */
@lombok.Getter
@lombok.RequiredArgsConstructor
public enum ConsoleErrors implements IErrors {

    CONSOLE_PROJECT_SPACE_NOT_FOUND(404),
    CONSOLE_PROJECT_NOT_FOUND(404),
    CONSOLE_PROJECT_ARCHIVED(422),
    CONSOLE_PROJECT_STATE_CONFLICT(409),
    CONSOLE_NAME_CONFLICT(409),
    CONSOLE_PROJECT_SPACE_NOT_EMPTY(409, Logger.INFO),
    CONSOLE_PROJECT_SPACE_CYCLE_DETECTED(422),
    CONSOLE_ACCESS_DENIED(403),
    CONSOLE_MEMBER_NOT_FOUND(404),
    CONSOLE_MEMBER_LAST_OWNER(409),
    CONSOLE_REPO_ALREADY_BOUND(409),
    CONSOLE_REPO_NOT_FOUND(404),
    CONSOLE_REPO_ARCHIVED(422),
    CONSOLE_REPO_STATE_CONFLICT(409),
    CONSOLE_REMOTE_SOURCE_UNAVAILABLE(422, Logger.INFO),
    CONSOLE_REMOTE_REQUEST_FAILED(500, Logger.WARN),
    CONSOLE_MFA_NOT_ENROLLED(409),
    CONSOLE_MFA_ALREADY_ENABLED(422),
    CONSOLE_MFA_CODE_INVALID(422),
    CONSOLE_MFA_CHALLENGE_INVALID(401),
    CONSOLE_INTERNAL(500),
    ;

    private final int status;
    private final Logger logger;

    ConsoleErrors(int status) {
        this(status, Logger.DEBUG);
    }
}
