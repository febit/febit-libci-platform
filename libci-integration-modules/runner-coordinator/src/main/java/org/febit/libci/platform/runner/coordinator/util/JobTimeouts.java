/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.util;

import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.ci.CiOption;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import static org.febit.lang.util.Defaults.nvl;

@UtilityClass
public class JobTimeouts {

    public static final int SCRIPT_TIMEOUT_DEFAULT_SECONDS = 3600;

    private static final int JOB_TOKEN_MARGIN_SECONDS = 600;

    public static int resolveTimeoutSeconds(JobSpec spec) {
        return resolveTimeoutSeconds(spec, null);
    }

    public static int resolveTimeoutSeconds(JobSpec spec, @Nullable Integer fallbackSeconds) {
        var timeout = spec.timeout();
        if (timeout == null || timeout.isNever()) {
            return nvl(fallbackSeconds, SCRIPT_TIMEOUT_DEFAULT_SECONDS);
        }
        return (int) Math.min(timeout.toSeconds(), Integer.MAX_VALUE);
    }

    /**
     * The token has to outlive the attempt: the runner cannot refresh its job token.
     */
    public static int jobTokenTtlSeconds(JobSpec spec) {
        // Must saturate instead of wrapping: the token must never be shorter than the attempt.
        var budget = (long) resolveTimeoutSeconds(spec, CiOption.Defaults.BUILD_TIMEOUT)
                + SCRIPT_TIMEOUT_DEFAULT_SECONDS
                + JOB_TOKEN_MARGIN_SECONDS;
        return (int) Math.min(budget, Integer.MAX_VALUE);
    }
}
