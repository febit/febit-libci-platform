/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.security.SecretString;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class PasswordHashEncoderTest {

    private final PasswordHashEncoder encoder = new PasswordHashEncoder();

    @Test
    void encodeProducesBcryptHash() {
        var hash = encoder.encode(SecretString.of("password123"));
        assertThat(hash).startsWith("$2a$");
        assertThat(hash).hasSize(60);
    }

    @TableTest("""
            Scenario          | rawPassword | expectMatch
            correct password  | password123 | true
            wrong password    | wrong       | false
            """)
    void matches(String rawPassword, boolean expectMatch) {
        var hash = encoder.encode(SecretString.of("password123"));
        assertThat(encoder.matches(SecretString.of(rawPassword), hash))
                .as("rawPassword=%s", rawPassword)
                .isEqualTo(expectMatch);
    }

    @Test
    void nullRawPasswordIsRejected() {
        var hash = encoder.encode(SecretString.of("password123"));

        assertThrows(NullPointerException.class, () -> encoder.matches(null, hash));
    }

    @Test
    void encodeIsSaltedSoHashesDiffer() {
        var a = encoder.encode(SecretString.of("password123"));
        var b = encoder.encode(SecretString.of("password123"));
        assertNotEquals(b, a);
        assertTrue(encoder.matches(SecretString.of("password123"), a));
        assertTrue(encoder.matches(SecretString.of("password123"), b));
    }
}
