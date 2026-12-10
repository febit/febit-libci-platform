/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.util;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

@UtilityClass
public class ProjectPaths {

    private static final String SEPARATOR = "/";

    public static String fullPath(@Nullable String parent, String path) {
        return parent == null || parent.isEmpty() ? path : parent + SEPARATOR + path;
    }
}
