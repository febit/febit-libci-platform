/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.crypto;

import org.febit.lang.util.Maps;

import org.febit.libci.platform.boot.config.CipherProps;
import org.febit.libci.platform.common.crypto.CryptoException;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import java.util.Map;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
final class Keyring {
    private final Map<String, KeyMaterial> keys;

    static Keyring from(CipherProps props) {
        var resolved = Maps.mapping(
                props.keys().entrySet(),
                Map.Entry::getKey,
                e -> KeyMaterial.from(e.getKey(), e.getValue())
        );
        return new Keyring(Map.copyOf(resolved));
    }

    KeyMaterial.Entry requireActive(String keyId) throws CryptoException {
        var key = keys.get(keyId);
        if (key == null) {
            throw new CryptoException("Cipher key not found: keyId=" + keyId);
        }
        return key.requireActive();
    }

    KeyMaterial.Entry require(String keyId, String version) throws CryptoException {
        var key = keys.get(keyId);
        var entry = key == null ? null : key.versions().get(version);
        if (entry == null) {
            throw new CryptoException(
                    "Cipher key not found: keyId=%s, version=%s".formatted(keyId, version)
            );
        }
        return entry;
    }
}
