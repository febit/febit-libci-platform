/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.util.Texts;

import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public record JwtDescriber(
        int parts,
        int tokenLen,
        @Nullable Integer payloadLen,
        @Nullable String header
) {

    private static final Base64.Decoder BASE64_URL = Base64.getUrlDecoder();

    private static final int HEADER_MAX_LEN = 96;

    public static JwtDescriber describe(@Nullable SecretString token) {
        if (token == null || token.isEmpty()) {
            return new JwtDescriber(0, 0, null, null);
        }
        var plain = token.reveal();
        var parts = plain.split("\\.", -1);
        if (parts.length != 3) {
            return new JwtDescriber(parts.length, plain.length(), null, null);
        }
        return new JwtDescriber(3, plain.length(), parts[1].length(), decodeHeader(parts[0]));
    }

    @Nullable
    private static String decodeHeader(String raw) {
        try {
            return Texts.abbreviate(
                    new String(BASE64_URL.decode(raw), StandardCharsets.UTF_8),
                    HEADER_MAX_LEN
            );
        } catch (IllegalArgumentException e) {
            // Never echo the raw token: even a malformed prefix is credential material that leaks into logs.
            return null;
        }
    }
}
