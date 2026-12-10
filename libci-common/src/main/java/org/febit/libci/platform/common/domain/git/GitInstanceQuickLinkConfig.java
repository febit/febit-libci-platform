/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class GitInstanceQuickLinkConfig {

    @Nullable
    private GiteaBot giteaBot;

    @lombok.Getter
    @lombok.Setter
    public static class GiteaBot {

        public static final int MAX_USERNAME_PREFIX_LENGTH = 64;
        public static final int MAX_EMAIL_SUFFIX_LENGTH = 120;

        @Nullable
        @Size(max = MAX_USERNAME_PREFIX_LENGTH)
        private String usernamePrefix;
        @Nullable
        @Size(max = MAX_EMAIL_SUFFIX_LENGTH)
        private String emailSuffix;
    }
}
