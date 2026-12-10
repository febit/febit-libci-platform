/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.util;

import org.febit.boot.util.IErrors;

/**
 * Codes must keep the {@code RUNNER_*} prefix: the flat code space is shared with {@code CONSOLE_*} and {@code WEBHOOK_*}.
 */
@lombok.Getter
@lombok.RequiredArgsConstructor
public enum RunnerErrors implements IErrors {

    RUNNER_MANAGER_UNSUPPORTED(501, Logger.WARN),
    RUNNER_JOB_ROUTER_UNSUPPORTED(501, Logger.WARN),
    RUNNER_TRACE_TOO_LARGE(413, Logger.WARN),
    RUNNER_TRACE_RANGE_MISMATCH(416, Logger.INFO),
    RUNNER_TRACE_CHECKSUM_MISMATCH(412, Logger.INFO),
    RUNNER_UPLOAD_TOO_LARGE(413, Logger.WARN),
    RUNNER_REGISTRATION_DISALLOWED(410, Logger.WARN),
    RUNNER_FORCE_RESET_UNSUPPORTED(501, Logger.WARN),
    ;

    private final int status;
    private final Logger logger;
}
