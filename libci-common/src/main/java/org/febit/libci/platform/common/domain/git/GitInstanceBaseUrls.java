/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git;

import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.HttpUrl;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record GitInstanceBaseUrls(
        @Nullable
        @HttpUrl
        @Size(max = FieldLimits.MAX_GIT_INSTANCE_URL_LENGTH)
        String web,
        @Nullable
        @HttpUrl
        @Size(max = FieldLimits.MAX_GIT_INSTANCE_URL_LENGTH)
        String api,
        @Nullable
        @HttpUrl
        @Size(max = FieldLimits.MAX_GIT_INSTANCE_URL_LENGTH)
        String repoHttp,
        @Nullable
        @HttpUrl
        @Size(max = FieldLimits.MAX_GIT_INSTANCE_URL_LENGTH)
        String repoHttps,
        @Nullable
        @Size(max = FieldLimits.MAX_GIT_INSTANCE_URL_LENGTH)
        String repoSsh
) {

    public static GitInstanceBaseUrls empty() {
        return new GitInstanceBaseUrls(null, null, null, null, null);
    }
}
