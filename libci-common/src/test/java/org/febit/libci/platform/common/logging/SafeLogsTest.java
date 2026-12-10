/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.logging;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.security.SensitiveValue;

import static org.assertj.core.api.Assertions.assertThat;

class SafeLogsTest {

    record Secret(String value) implements SensitiveValue {
    }

    record Holder(String name, SensitiveValue secret) {
    }

    @Test
    void redactsNestedSensitiveValue() {
        var json = SafeLogs.json(new Holder("n", new Secret("s3cr3t")));

        assertThat(json)
                .contains("<redacted>")
                .doesNotContain("s3cr3t");
    }

    @Test
    void redactsSecretString() {
        assertThat(SafeLogs.json(SecretString.of("s3cr3t"))).isEqualTo("\"<redacted>\"");
    }

    @Test
    void redactsCipherBlob() {
        var json = SafeLogs.json(new CipherBlob("iv-value", "ct-value"));

        assertThat(json)
                .contains("<redacted>")
                .doesNotContain("iv-value")
                .doesNotContain("ct-value");
    }

    @Test
    void leavesSharedJacksonUntouched() {
        var json = JacksonUtils.toJsonString(new Secret("s3cr3t"));

        assertThat(json).contains("s3cr3t");
    }
}
