/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.crypto;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.boot.config.CipherProps;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.common.PasswordCredential;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.security.SecretString;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StaticStoredValueCipherTest {

    private static final String KEY_ID = "ci-variable";

    private static String randomKey() {
        var bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static StoredValueCipher cipher(String keyId, String secretKey) {
        return cipher(keyId, secretKey, "AES_256_GCM");
    }

    private static StoredValueCipher cipher(String keyId, String secretKey, String alg) {
        var props = new CipherProps(Map.of(
                keyId, new CipherProps.CipherKey("1", List.of(new CipherProps.KeyEntry("1", SecretString.of(secretKey), alg)))
        ));
        return new StaticStoredValueCipher(props);
    }

    @Test
    void encryptDecryptRoundtrip() throws CryptoException {
        var c = cipher(KEY_ID, randomKey());
        var payload = c.encryptUtf8("super-secret", KEY_ID);
        assertNotNull(payload);
        assertNotEquals("super-secret", payload.blob().ct());
        assertEquals("super-secret", c.decryptUtf8(payload, payload.blob()));
    }

    @Test
    void tamperedCiphertextFails() throws CryptoException {
        var c = cipher(KEY_ID, randomKey());
        var payload = c.encryptUtf8("secret", KEY_ID);
        var tampered = new CipherBlob(payload.blob().iv(), payload.blob().ct() + "x");
        assertThrows(CryptoException.class, () -> c.decryptUtf8(payload, tampered));
    }

    @Test
    void decryptUsesEmbeddedKeyRef() throws CryptoException {
        var k1 = randomKey();
        var k2 = randomKey();
        var c = new StaticStoredValueCipher(new CipherProps(Map.of(
                "k1", new CipherProps.CipherKey("1", List.of(new CipherProps.KeyEntry("1", SecretString.of(k1), "AES_256_GCM"))),
                "k2", new CipherProps.CipherKey("1", List.of(new CipherProps.KeyEntry("1", SecretString.of(k2), "AES_256_GCM")))
        )));
        var payload = c.encryptUtf8("shared-secret", "k2");
        assertEquals("k2", payload.keyRef().id());
        assertEquals("shared-secret", c.decryptUtf8(payload, payload.blob()));
    }

    @Test
    void missingKeyThrows() {
        var c = cipher(KEY_ID, randomKey());
        assertThrows(CryptoException.class, () -> c.encryptUtf8("x", "missing"));
    }

    @Test
    void invalidKeyLengthThrows() {
        var bad = Base64.getEncoder().encodeToString("tooshort".getBytes());
        assertThrows(IllegalStateException.class, () -> new StaticStoredValueCipher(new CipherProps(Map.of(
                KEY_ID, new CipherProps.CipherKey("1", List.of(new CipherProps.KeyEntry("1", SecretString.of(bad), "AES_256_GCM")))
        ))));
    }

    @Test
    void decryptRejectsPayloadWithoutKeyRef() throws CryptoException {
        var c = cipher(KEY_ID, randomKey());
        var payload = c.encryptUtf8("secret", KEY_ID);

        var ex = assertThrows(CryptoException.class,
                () -> c.decrypt(new CipherPayload(null, payload.blob()), payload.blob()));

        assertThat(ex).hasMessageContaining("missing key reference");
    }

    @Test
    void decryptRejectsPayloadWithoutBlob() throws CryptoException {
        var c = cipher(KEY_ID, randomKey());
        var payload = c.encryptUtf8("secret", KEY_ID);

        var ex = assertThrows(CryptoException.class,
                () -> c.decrypt(payload, null));

        assertThat(ex).hasMessageContaining("missing blob");
    }

    @Test
    void decryptRejectsBlobFieldNotBase64() throws CryptoException {
        var c = cipher(KEY_ID, randomKey());
        var payload = c.encryptUtf8("secret", KEY_ID);

        var ex = assertThrows(CryptoException.class,
                () -> c.decrypt(payload, new CipherBlob("not-base64!!", payload.blob().ct())));

        assertThat(ex).hasMessageContaining("Failed to decode cipher blob field 'iv'");
    }

    @Test
    void encryptRejectsUnsupportedConfiguredAlg() {
        var c = cipher(KEY_ID, randomKey(), "DES_CBC");

        var ex = assertThrows(CryptoException.class,
                () -> c.encryptUtf8("secret", KEY_ID));

        assertThat(ex).hasMessageContaining("Unsupported cipher alg: DES_CBC");
    }

    @Test
    void decryptRejectsUnsupportedConfiguredAlg() throws CryptoException {
        var c = cipher(KEY_ID, randomKey(), "DES_CBC");
        var supported = cipher(KEY_ID, randomKey());
        var payload = supported.encryptUtf8("secret", KEY_ID);

        var ex = assertThrows(CryptoException.class,
                () -> c.decrypt(payload, payload.blob()));

        assertThat(ex).hasMessageContaining("Unsupported cipher alg: DES_CBC");
    }

    @Test
    void keyRefVersionLocatesAlgAndKey() throws CryptoException {
        var keyV1 = randomKey();
        var keyV2 = randomKey();
        var props = new CipherProps(Map.of(KEY_ID, new CipherProps.CipherKey("2", List.of(
                new CipherProps.KeyEntry("1", SecretString.of(keyV1), "AES_256_GCM"),
                new CipherProps.KeyEntry("2", SecretString.of(keyV2), "AES_256_GCM")
        ))));
        var c = new StaticStoredValueCipher(props);

        var latest = c.encryptUtf8("latest", KEY_ID);
        assertEquals("2", latest.keyRef().version());

        var legacyBlob = cipher(KEY_ID, keyV1).encryptUtf8("legacy", KEY_ID).blob();
        var legacy = new CipherPayload(
                new CryptoKeyRef(KEY_ID, "1"), legacyBlob);
        assertEquals("legacy", c.decryptUtf8(legacy, legacy.blob()));
        assertEquals("latest", c.decryptUtf8(latest, latest.blob()));
    }

    @Test
    void decryptNullable_returnsNullWhenCredentialMissing() throws CryptoException {
        var c = cipher(KEY_ID, randomKey());

        assertNull(c.decryptNullable(null));
    }

    @Test
    void decryptNullable_returnsPlainCredential() throws CryptoException {
        var c = cipher(KEY_ID, randomKey());
        var payload = c.encryptUtf8("secret", KEY_ID);

        var plain = c.decryptNullable(new PasswordCredential(payload.keyRef(), "bot", payload.blob()));

        assertNotNull(plain);
        assertEquals("bot", plain.username());
        assertEquals("secret", plain.password().reveal());
    }
}
