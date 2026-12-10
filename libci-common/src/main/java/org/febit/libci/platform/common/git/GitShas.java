/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.git;

import org.apache.commons.lang3.StringUtils;

import org.febit.libci.platform.common.validation.ValidateUtils;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

@UtilityClass
public class GitShas {

    public static final int CI_SHORT_LENGTH = 8;

    public static final int REPO_SHORT_SHA_LENGTH = 10;

    public static final String ZERO = "0000000000000000000000000000000000000000";

    public static String shortSha(String sha) {
        return shortSha(sha, REPO_SHORT_SHA_LENGTH);
    }

    public static boolean isZero(@Nullable String sha) {
        return ZERO.equals(sha);
    }

    public static boolean isCommitId(@Nullable String sha) {
        if (sha == null || sha.isEmpty()) {
            return false;
        }
        return ValidateUtils.verifyGitCommitSha(
                sha,
                ValidateUtils.SHA1_LENGTH,
                ValidateUtils.SHA256_LENGTH
        ).isEmpty();
    }

    public static String shortSha(String sha, int length) {
        return StringUtils.truncate(sha, length);
    }
}
