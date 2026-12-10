/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.git;

import org.apache.commons.lang3.StringUtils;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

/**
 * Repo path helpers. A repo path is {@code owner/repo} as the host spells it; hosts key it case-insensitively, and the
 * surrounding slashes are not part of the identity.
 */
@UtilityClass
public class GitRepoPaths {

    private static final char SEPARATOR = '/';

    public static String normalize(String path) {
        return StringUtils.strip(path, String.valueOf(SEPARATOR));
    }

    /**
     * Whether two spellings name the same repository. A missing path never matches one.
     */
    public static boolean isSame(@Nullable String left, @Nullable String right) {
        if (left == null || right == null) {
            return false;
        }
        return normalize(left).equalsIgnoreCase(normalize(right));
    }
}
