/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.jspecify.annotations.Nullable;

public record JobClaimVO(
        @Nullable JobStateVO job,
        JobClaimResult.@Nullable Rejected rejected
) {

    public JobClaimResult toResult() {
        if (rejected != null) {
            return rejected;
        }
        return job == null
                ? JobClaimResult.Rejected.NOT_FOUND
                : new ClaimedJob(job);
    }

    public static JobClaimVO of(JobClaimResult result) {
        return switch (result) {
            case ClaimedJob claimed -> new JobClaimVO(claimed.state(), null);
            case JobClaimResult.Rejected rejected -> new JobClaimVO(null, rejected);
        };
    }
}
