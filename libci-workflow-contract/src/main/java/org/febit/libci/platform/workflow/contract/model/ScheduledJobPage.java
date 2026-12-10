/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Cursor page of SCHEDULED jobs.
 *
 * <p>{@code revision} is the etcd revision of this page's first read: it splits "removed before the snapshot" from "added after it".
 *
 * @param nextAfter {@code null} on the last page
 */
public record ScheduledJobPage(
        List<JobStateVO> rows,
        @Nullable String nextAfter,
        long revision
) {
}
