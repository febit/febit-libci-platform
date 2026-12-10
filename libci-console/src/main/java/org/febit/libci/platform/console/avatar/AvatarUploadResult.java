/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import com.fasterxml.jackson.annotation.JsonProperty;

import org.febit.libci.platform.common.domain.avatar.AvatarCrop;
import org.febit.libci.platform.common.domain.avatar.AvatarImageFormat;

/**
 * JSON keys stay the legacy {@code master*} names for client compatibility; only the code-level concept is original.
 */
public record AvatarUploadResult(
        int width,
        int height,
        AvatarCrop crop,
        @JsonProperty("masterFormat") AvatarImageFormat originalFormat,
        @JsonProperty("masterContentType") String originalContentType,
        @JsonProperty("masterBase64") String originalBase64
) {
}
