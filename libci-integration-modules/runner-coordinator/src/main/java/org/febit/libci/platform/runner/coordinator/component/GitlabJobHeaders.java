/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.component;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import jakarta.servlet.http.HttpServletResponse;

@UtilityClass
public class GitlabJobHeaders {

    private static final String JOB_STATUS = "Job-Status";
    private static final String TRACE_UPDATE_INTERVAL = "X-GitLab-Trace-Update-Interval";

    public static void apply(
            HttpServletResponse response,
            @Nullable Integer updateInterval,
            JobAttemptStatus status
    ) {
        if (updateInterval != null) {
            response.addIntHeader(TRACE_UPDATE_INTERVAL, updateInterval);
        }
        switch (status) {
            case CREATED,
                 MANUAL,
                 PENDING,
                 PREPARING,
                 DELAYED,
                 SCHEDULED,
                 SKIPPED,
                 CANCELED,
                 FAILED,
                 SUCCESS -> {
            }
            case RUNNING,
                 CANCELING -> response.addHeader(JOB_STATUS, status.getValue());
        }
    }
}
