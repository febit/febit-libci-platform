/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.crypto;

import org.febit.lang.util.Maps;

import org.febit.libci.platform.boot.config.CipherProps;
import org.febit.libci.platform.common.security.SecretString;

import java.util.Base64;
import java.util.Map;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

record KeyMaterial(
        String activeVersion,
        Map<String, Entry> versions
) {
    private static final int KEY_LENGTH_BYTES = 32;

    record Entry(String version, SecretKey key, String alg) {
    }

    static KeyMaterial from(String keyId, CipherProps.CipherKey source) {
        var entries = source.versions();
        var versions = Maps.mapping(
                entries,
                CipherProps.KeyEntry::version,
                e -> new Entry(e.version(), decodeKey(keyId, e.key()), e.alg())
        );
        if (versions.size() != entries.size()) {
            throw new IllegalStateException("Duplicate cipher key version: keyId=" + keyId);
        }
        if (!versions.containsKey(source.active())) {
            throw new IllegalStateException(
                    "Active cipher key version not found: keyId=" + keyId
                            + ", version=" + source.active()
            );
        }
        return new KeyMaterial(source.active(), Map.copyOf(versions));
    }

    Entry requireActive() {
        return versions.get(activeVersion);
    }

    private static SecretKey decodeKey(String keyId, SecretString encodedKey) {
        try {
            var bytes = Base64.getDecoder().decode(encodedKey.reveal());
            if (bytes.length != KEY_LENGTH_BYTES) {
                throw new IllegalStateException(
                        "Cipher key must be %s bytes (AES-256), but got %s bytes for keyId=%s"
                                .formatted(KEY_LENGTH_BYTES, bytes.length, keyId)
                );
            }
            return new SecretKeySpec(bytes, "AES");
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Failed to decode cipher key for keyId=" + keyId, e);
        }
    }
}
