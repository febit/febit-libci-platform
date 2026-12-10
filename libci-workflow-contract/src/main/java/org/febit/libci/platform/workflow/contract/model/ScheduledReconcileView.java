/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import java.util.List;

public record ScheduledReconcileView(
        long revision,
        List<JobStateVO> scheduled
) {
}
