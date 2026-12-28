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

    public static JobClaimVO of(JobClaimResult result) {
        return switch (result) {
            case ClaimedJob<?> claimed -> new JobClaimVO(
                    JobStateVO.of(claimed.key(), claimed.state(), claimed.version()), null);
            case JobClaimResult.Rejected rejected -> new JobClaimVO(null, rejected);
        };
    }
}
