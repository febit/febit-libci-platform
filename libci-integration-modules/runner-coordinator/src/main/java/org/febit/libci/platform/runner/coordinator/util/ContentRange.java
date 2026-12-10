/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.util;

import org.jspecify.annotations.Nullable;

public record ContentRange(
        long start,
        long endInclusive
) {
    private static final ContentRange INVALID = new ContentRange(-1, -1);

    public static ContentRange of(@Nullable String value) {
        if (value == null) {
            return INVALID;
        }
        // GitLab V4 accepts "bytes <start>-<end>/<total>", "<start>-<end>/<total>" and "<start>-<end>".
        var range = value.trim();
        if (range.startsWith("bytes")) {
            var idx = range.indexOf(' ');
            if (idx < 0) {
                return INVALID;
            }
            range = range.substring(idx + 1).trim();
        }
        var slash = range.indexOf('/');
        if (slash >= 0) {
            range = range.substring(0, slash);
        }
        var dash = range.indexOf('-');
        if (dash <= 0 || dash == range.length() - 1) {
            return INVALID;
        }
        try {
            var start = Long.parseLong(range.substring(0, dash).trim());
            var endInclusive = Long.parseLong(range.substring(dash + 1).trim());
            return new ContentRange(start, endInclusive);
        } catch (NumberFormatException e) {
            return INVALID;
        }
    }

    public boolean isValid() {
        return start >= 0 && endInclusive >= 0 && endInclusive >= start;
    }
}
