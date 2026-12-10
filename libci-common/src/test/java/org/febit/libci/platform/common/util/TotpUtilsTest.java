/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.security.SecretString;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TotpUtilsTest {

    private static final SecretString RFC_SECRET = SecretString.of(TotpUtils.encodeBase32(
            "12345678901234567890".getBytes(StandardCharsets.US_ASCII)
    ));

    @TableTest("""
            Scenario          | code    | time        | expectValid
            rfc vector 1      | 287082  | 59          | true
            rfc vector 2      | 081804  | 1111111109  | true
            rfc vector 3      | 279037  | 2000000000  | true
            one step drift    | 287082  | 89          | true
            wrong code        | 000000  | 59          | false
            truncated code    | 28708   | 59          | false
            alphanumeric code | 28708a  | 59          | false
            null code         |         | 59          | false
            """)
    void verify(String code, int time, boolean expectValid) {
        var actual = TotpUtils.verify(RFC_SECRET, SecretString.ofNullable(code), Instant.ofEpochSecond(time));
        assertThat(actual).as("code=%s time=%s", code, time).isEqualTo(expectValid);
    }

    @Test
    void generatesRfcVector() {
        assertThat(TotpUtils.generateCode(RFC_SECRET, Instant.ofEpochSecond(59))).isEqualTo("287082");
    }

    @Test
    void base32RoundTripsSecrets() {
        var secret = TotpUtils.newSecret();
        assertThat(secret.reveal()).hasSize(32);
        var decoded = TotpUtils.decodeBase32(secret.reveal());
        assertThat(decoded).hasSize(20);
        assertThat(decoded).isNotNull();
        assertThat(TotpUtils.encodeBase32(decoded)).isEqualTo(secret.reveal());
    }

    @Test
    void otpauthUriCarriesLabelIssuerAndSecret() {
        var uri = TotpUtils.otpauthUri("LibCI", "deploy bot", SecretString.of("ABC234"));

        assertThat(uri)
                .startsWith("otpauth://totp/LibCI:deploy%20bot?")
                .contains("secret=ABC234")
                .contains("issuer=LibCI")
                .contains("algorithm=SHA1")
                .contains("digits=6")
                .contains("period=30");
    }
}
