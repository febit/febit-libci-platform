/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.crypto;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.boot.config.CipherProps;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.security.SecretString;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class KeyringTest {

    private static final String KEY_ID = "ci-variable";

    private static String randomKey() {
        var bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static final String ALG = "AES_256_GCM";

    private static CipherProps.KeyEntry entry(String version, String key) {
        return new CipherProps.KeyEntry(version, SecretString.of(key), ALG);
    }

    private static Keyring keyring(String active, CipherProps.KeyEntry... entries) {
        return Keyring.from(new CipherProps(Map.of(
                KEY_ID, new CipherProps.CipherKey(active, List.of(entries))
        )));
    }

    @Test
    void requireActive_returnsActiveVersion() throws CryptoException {
        var second = randomKey();
        var ring = keyring("2", entry("1", randomKey()), entry("2", second));

        var material = ring.requireActive(KEY_ID);

        assertEquals("2", material.version());
        assertEquals(ALG, material.alg());
        assertArrayEquals(Base64.getDecoder().decode(second), material.key().getEncoded());
    }

    @Test
    void require_resolvesHistoricalVersion() throws CryptoException {
        var first = randomKey();
        var ring = keyring("2", entry("1", first), entry("2", randomKey()));

        var key = ring.require(KEY_ID, "1");

        assertEquals("1", key.version());
        assertEquals(ALG, key.alg());
        assertArrayEquals(Base64.getDecoder().decode(first), key.key().getEncoded());
    }

    @Test
    void requireActive_rejectsUnknownKeyId() {
        var ring = keyring("1", entry("1", randomKey()));

        var ex = assertThrows(CryptoException.class, () -> ring.requireActive("missing"));

        assertThat(ex).hasMessageContaining("keyId=missing");
    }

    @Test
    void require_rejectsUnknownVersion() {
        var ring = keyring("1", entry("1", randomKey()));

        var ex = assertThrows(CryptoException.class, () -> ring.require(KEY_ID, "9"));

        assertThat(ex).hasMessageContaining("keyId=" + KEY_ID)
                .hasMessageContaining("version=9");
    }

    @Test
    void from_rejectsActiveVersionNotDeclared() {
        var ex = assertThrows(IllegalStateException.class,
                () -> keyring("9", entry("1", randomKey())));

        assertThat(ex).hasMessageContaining("Active cipher key version not found");
    }

    @Test
    void from_rejectsKeyShorterThanAes256() {
        var shortKey = Base64.getEncoder().encodeToString(new byte[16]);

        var ex = assertThrows(IllegalStateException.class,
                () -> keyring("1", entry("1", shortKey)));

        assertThat(ex).hasMessageContaining("must be 32 bytes");
    }

    @Test
    void from_rejectsNonBase64Key() {
        var ex = assertThrows(IllegalStateException.class,
                () -> keyring("1", entry("1", "not-base64!!")));

        assertThat(ex).hasMessageContaining("Failed to decode cipher key");
    }

    @Test
    void from_rejectsDuplicateVersion() {
        var ex = assertThrows(IllegalStateException.class,
                () -> keyring("1", entry("1", randomKey()), entry("1", randomKey())));

        assertThat(ex).hasMessageContaining("Duplicate cipher key version");
    }
}
