/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.NonNull;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaVerification(
        String payload,
        String reason,
        String signature,
        GiteaPayloadUser signer,
        @NonNull Boolean verified
) {
}
