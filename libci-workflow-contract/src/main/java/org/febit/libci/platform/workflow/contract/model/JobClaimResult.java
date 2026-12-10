/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

public sealed interface JobClaimResult
        permits ClaimedJob, JobClaimResult.Rejected {

    enum Rejected implements JobClaimResult {
        NOT_FOUND,
        NOT_SCHEDULED,
        CAS_CONFLICT,
    }
}
