/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import org.apache.commons.lang3.StringUtils;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

@UtilityClass
public class Texts {

    private static final String ELLIPSIS = "...";

    public static @Nullable String firstLine(@Nullable String text) {
        if (text == null) {
            return null;
        }
        var line = StringUtils.substringBefore(text, "\n").trim();
        return line.isEmpty() ? null : line;
    }

    public static String abbreviate(String text, int max) {
        if (text.length() <= max) {
            return text;
        }
        return text.substring(0, max) + ELLIPSIS;
    }
}
