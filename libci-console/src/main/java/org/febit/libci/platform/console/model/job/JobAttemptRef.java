/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.job;

public record JobAttemptRef(
        long jobId,
        int attempt
) {

    public static JobAttemptRef of(long jobId, int attempt) {
        return new JobAttemptRef(jobId, attempt);
    }
}
