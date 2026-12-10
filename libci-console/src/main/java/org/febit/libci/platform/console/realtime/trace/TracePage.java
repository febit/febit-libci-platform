/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.trace;

import org.jspecify.annotations.Nullable;

import java.util.List;

// Wire contract of both the HTTP page and the SSE `trace` event: 1-based lines, `after` inclusive, `before` exclusive.
public record TracePage(
        List<TraceLine> lines,
        long startLine,
        long nextAfter,
        @Nullable Long nextBefore,
        long totalLines,
        boolean truncated,
        boolean lastLineComplete,
        boolean finished
) {

    public static TracePage empty(long totalLines, boolean finished) {
        return new TracePage(List.of(), 1, 1, null, totalLines, false, true, finished);
    }
}
