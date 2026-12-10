/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record AuthAttrs(
        @JsonProperty("jid")
        @Nullable Long jobId,

        @JsonProperty("jattempt")
        @Nullable Integer jobAttempt,

        @JsonProperty("gitrepo")
        @Nullable Long gitRepoId,

        @JsonProperty("wv")
        @Nullable Integer webhookVersion,

        @JsonProperty("cid")
        @Nullable Long credentialId
) {
    private static final AuthAttrs EMPTY = builder().build();

    public static AuthAttrs empty() {
        return EMPTY;
    }
}
