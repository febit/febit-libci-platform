/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import org.apache.commons.codec.CodecPolicy;
import org.apache.commons.codec.binary.Base32;
import org.apache.commons.codec.digest.HmacAlgorithms;
import org.apache.commons.codec.digest.HmacUtils;

import org.febit.libci.platform.common.security.SecretString;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;

@UtilityClass
public class TotpUtils {

    private static final Base32 BASE32 = Base32.builder()
            .setDecodingPolicy(CodecPolicy.STRICT)
            .get();

    private static final int SECRET_BYTES = 20;
    private static final int DIGITS = 6;
    private static final int PERIOD_SECONDS = 30;
    private static final int DRIFT_STEPS = 1;

    private static final int MODULO = 1_000_000;

    private static final SecureRandom RANDOM = new SecureRandom();

    public static SecretString newSecret() {
        var bytes = new byte[SECRET_BYTES];
        RANDOM.nextBytes(bytes);
        return SecretString.of(encodeBase32(bytes));
    }

    public static boolean verify(SecretString secret, @Nullable SecretString code, Instant now) {
        var normalized = normalizeCode(code == null ? null : code.reveal());
        if (normalized == null) {
            return false;
        }
        var key = decodeBase32(secret.reveal());
        if (key == null) {
            return false;
        }
        var expected = normalized.getBytes(StandardCharsets.US_ASCII);
        var step = now.getEpochSecond() / PERIOD_SECONDS;
        for (var offset = -DRIFT_STEPS; offset <= DRIFT_STEPS; offset++) {
            if (MessageDigest.isEqual(codeAt(key, step + offset), expected)) {
                return true;
            }
        }
        return false;
    }

    public static String generateCode(SecretString secret, Instant now) {
        var key = decodeBase32(secret.reveal());
        if (key == null) {
            throw new IllegalArgumentException("Invalid TOTP secret");
        }
        return new String(codeAt(key, now.getEpochSecond() / PERIOD_SECONDS), StandardCharsets.US_ASCII);
    }

    /**
     * The returned URI embeds the seed in plain text for QR rendering; never write it to logs.
     */
    public static String otpauthUri(String issuer, String accountName, SecretString secret) {
        var label = encode(issuer) + ":" + encode(accountName);
        return "otpauth://totp/" + label
                + "?secret=" + secret.reveal()
                + "&issuer=" + encode(issuer)
                + "&algorithm=SHA1&digits=" + DIGITS + "&period=" + PERIOD_SECONDS;
    }

    @Nullable
    private static String normalizeCode(@Nullable String code) {
        if (code == null) {
            return null;
        }
        var trimmed = code.trim();
        if (trimmed.length() != DIGITS) {
            return null;
        }
        for (var i = 0; i < trimmed.length(); i++) {
            if (!Character.isDigit(trimmed.charAt(i))) {
                return null;
            }
        }
        return trimmed;
    }

    private static byte[] codeAt(byte[] key, long step) {
        var counter = new byte[8];
        for (var i = 7; i >= 0; i--) {
            counter[i] = (byte) (step & 0xFF);
            step >>>= 8;
        }
        var hash = new HmacUtils(HmacAlgorithms.HMAC_SHA_1, key).hmac(counter);
        var offset = hash[hash.length - 1] & 0x0F;
        var binary = ((hash[offset] & 0x7F) << 24)
                | ((hash[offset + 1] & 0xFF) << 16)
                | ((hash[offset + 2] & 0xFF) << 8)
                | (hash[offset + 3] & 0xFF);
        return String.format(Locale.ROOT, "%0" + DIGITS + "d", binary % MODULO)
                .getBytes(StandardCharsets.US_ASCII);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    static String encodeBase32(byte[] bytes) {
        return BASE32.encodeAsString(bytes);
    }

    @Nullable
    static byte[] decodeBase32(String value) {
        var clean = value.trim().replace("=", "").replace(" ", "");
        // Base32 skips non-alphabet bytes; reject them so a corrupted secret cannot still verify.
        for (var i = 0; i < clean.length(); i++) {
            if (!BASE32.isInAlphabet((byte) clean.charAt(i))) {
                return null;
            }
        }
        try {
            return BASE32.decode(clean);
        } catch (IllegalArgumentException _) {
            return null;
        }
    }
}
