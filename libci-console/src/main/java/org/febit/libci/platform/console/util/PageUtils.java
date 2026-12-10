/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.util;

import lombok.experimental.UtilityClass;

/**
 * The frontend enforces the same bound, so keep them in sync.
 */
@UtilityClass
public class PageUtils {

    public static final int MAX_PAGE_SIZE = 500;

    public static final int MAX_ACTIVITY_DAYS = 365;

    public static int clampSize(int size) {
        return Math.clamp(size, 1, MAX_PAGE_SIZE);
    }

    public static int clampActivityDays(int days) {
        return Math.clamp(days, 1, MAX_ACTIVITY_DAYS);
    }
}
