/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.runner;

public record RunnerMaintenanceCounts(
        long enabled,
        long paused,
        long locked,
        long deregistered
) {
}
