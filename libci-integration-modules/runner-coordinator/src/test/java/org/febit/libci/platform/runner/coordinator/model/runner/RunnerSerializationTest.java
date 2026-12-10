/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.runner;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.security.SecretString;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.common.test.jsonpath.JsonPathAssert.assertJsonPath;

class RunnerSerializationTest {

    @Test
    void managerUnregister() {
        var form = new RunnerManagerUnregisterForm(null, "sys-1");
        assertJsonPath(JacksonUtils.toNamedMap(form))
                .isEqualTo("$.system_id", "sys-1");
    }

    @Test
    void unregister() {
        var form = new RunnerUnregisterForm(SecretString.of("abc"));
        assertJsonPath(JacksonUtils.toNamedMap(form))
                .isEqualTo("$.token", "abc");
    }

    @Test
    void verify() {
        var form = new RunnerVerifyForm(SecretString.of("tkn"), "sys-9");
        assertJsonPath(JacksonUtils.toNamedMap(form))
                .isEqualTo("$.token", "tkn")
                .isEqualTo("$.system_id", "sys-9");
    }

    @Test
    void verifyResponse() {
        var form = new RunnerVerifyVO(3L, Instant.parse("2026-10-05T00:00:00Z"));
        assertJsonPath(JacksonUtils.toNamedMap(form))
                .isEqualTo("$.id", 3L)
                .isNotNull("$.token_expires_at");
    }

    @Test
    void resetToken() {
        var form = new TokenResetForm(SecretString.of("tkn"));
        assertJsonPath(JacksonUtils.toNamedMap(form))
                .isEqualTo("$.token", "tkn");
    }

    @Test
    void resetTokenResponse() {
        var form = new TokenResetVO(SecretString.of("tkn"), Instant.parse("2026-10-05T00:00:00Z"));
        assertJsonPath(JacksonUtils.toNamedMap(form))
                .isEqualTo("$.token", "tkn")
                .isNotNull("$.token_expires_at");
    }

    @Test
    void tokenNeverLeaksInToString() {
        var secret = "super-secret-runner-token";
        assertThat(new RunnerUnregisterForm(SecretString.of(secret)).toString())
                .doesNotContain(secret)
                .contains("<redacted>");
        assertThat(new TokenResetVO(SecretString.of(secret), null).toString())
                .doesNotContain(secret)
                .contains("<redacted>");
    }
}
