/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component;

import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.workflow.contract.model.JobReport;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.util.List;

@UtilityClass
public class JobPolicy {

    public static boolean isAllowableFailure(@Nullable JobAttrs attrs, @Nullable Integer exitCode) {
        if (attrs == null) {
            return false;
        }
        var allowFailure = attrs.getAllowFailure();
        var allowExitCodes = attrs.getAllowExitCodes();

        if (!Boolean.TRUE.equals(allowFailure)) {
            return false;
        }
        if (allowExitCodes == null || allowExitCodes.isEmpty()) {
            return true;
        }
        if (exitCode == null) {
            return false;
        }
        return allowExitCodes.contains(exitCode);
    }

    public static boolean shouldRetry(JobReport result, JobAttrs attrs, boolean failureAllowed) {
        if (result.status() != JobAttemptStatus.FAILED) {
            return false;
        }
        if (result.stub().attempt() > attrs.getRetryMax()) {
            return false;
        }
        if (failureAllowed) {
            return false;
        }

        var retryExitCodes = attrs.getRetryExitCodes();
        var retryWhenOptions = attrs.getRetryWhen();
        boolean hasRetryExitCodes = retryExitCodes != null && !retryExitCodes.isEmpty();
        boolean hasRetryWhen = retryWhenOptions != null && !retryWhenOptions.isEmpty();

        if (!hasRetryExitCodes && !hasRetryWhen) {
            return true;
        }

        if (hasRetryExitCodes) {
            var exitCode = result.exitCode();
            if (exitCode == null || !retryExitCodes.contains(exitCode)) {
                return false;
            }
        }
        if (hasRetryWhen && !matchesRetryWhen(result.failureReason(), retryWhenOptions)) {
            return false;
        }

        return true;
    }

    private static boolean matchesRetryWhen(
            @Nullable String failureReason, List<JobSpec.RetryWhen> retryWhenOptions
    ) {
        for (var rw : retryWhenOptions) {
            if (rw.isAlways()) {
                return true;
            }
            if (failureReason != null && failureReason.equals(rw.getValue())) {
                return true;
            }
        }
        return false;
    }
}
