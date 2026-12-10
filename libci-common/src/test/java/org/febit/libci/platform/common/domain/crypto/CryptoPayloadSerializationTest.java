/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.crypto;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.common.test.jsonpath.JsonPathAssert.assertJsonPath;

class CryptoPayloadSerializationTest {

    @Test
    void cipherPayload_nested() {
        var payload = new CipherPayload(new CryptoKeyRef("k1", "v1"), new CipherBlob("iv", "ct"));
        assertJsonPath(JacksonUtils.toNamedMap(payload))
                .isEqualTo("$.keyRef.id", "k1")
                .isEqualTo("$.keyRef.version", "v1")
                .isEqualTo("$.blob.iv", "iv")
                .isEqualTo("$.blob.ct", "ct");
    }

    @Test
    void cryptoKeyRef() {
        var ref = new CryptoKeyRef("k", "v");
        assertJsonPath(JacksonUtils.toNamedMap(ref))
                .isEqualTo("$.id", "k")
                .isEqualTo("$.version", "v");
    }

    @Test
    void cipherBlob() {
        var blob = new CipherBlob("iv", "ct");
        assertJsonPath(JacksonUtils.toNamedMap(blob))
                .isEqualTo("$.iv", "iv")
                .isEqualTo("$.ct", "ct");
    }

    @Test
    void cipherBlobRedactsToString() {
        var blob = new CipherBlob("iv-value", "ct-value");

        assertThat(blob.toString())
                .doesNotContain("iv-value")
                .doesNotContain("ct-value")
                .contains("<redacted>");
    }
}
