/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.util;

import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.crypto.params.AsymmetricKeyParameter;
import org.bouncycastle.crypto.params.ECPrivateKeyParameters;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.params.Ed448PrivateKeyParameters;
import org.bouncycastle.crypto.params.RSAKeyParameters;
import org.bouncycastle.crypto.params.RSAPrivateCrtKeyParameters;
import org.bouncycastle.crypto.util.OpenSSHPrivateKeyUtil;
import org.bouncycastle.openssl.PEMEncryptedKeyPair;
import org.bouncycastle.openssl.PEMKeyPair;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcePEMDecryptorProviderBuilder;
import org.bouncycastle.util.io.pem.PemReader;
import org.febit.boot.util.Errors;
import org.febit.lang.protocol.BusinessException;

import org.febit.libci.platform.common.domain.common.SshKeyAlgorithm;
import org.febit.libci.platform.common.security.SecretString;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;

@UtilityClass
@Slf4j
public class SshKeyCodec {

    private static final String OPENSSH_HEADER = "-----BEGIN OPENSSH PRIVATE KEY-----";
    private static final byte[] OPENSSH_MAGIC = "openssh-key-v1\u0000".getBytes(StandardCharsets.US_ASCII);

    /**
     * Parses a private key with cryptography-grade validation and returns its algorithm type.
     */
    public static SshKeyAlgorithm parseKeyType(@Nullable SecretString privateKey, @Nullable SecretString passphrase) {
        if (privateKey == null || privateKey.isBlank()) {
            throw invalidKey();
        }
        var key = privateKey.reveal();
        var pass = passphrase == null ? null : passphrase.reveal();
        try {
            var type = key.contains(OPENSSH_HEADER)
                    ? parseOpenSsh(key, pass)
                    : parsePem(key, pass);
            if (type == null) {
                throw invalidKey();
            }
            return type;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception ignored) {
            log.trace("[SshKey] Unparsable private key");
            throw invalidKey();
        }
    }

    private static SshKeyAlgorithm parseOpenSsh(String privateKey, @Nullable String passphrase) throws Exception {
        byte[] blob;
        try (var reader = new PemReader(new StringReader(privateKey))) {
            var pem = reader.readPemObject();
            if (pem == null || pem.getType() == null || !pem.getType().contains("OPENSSH PRIVATE KEY")) {
                throw invalidKey();
            }
            blob = pem.getContent();
        }
        if (!startsWithMagic(blob)) {
            throw invalidKey();
        }
        var passBytes = passphrase != null ? passphrase.getBytes(StandardCharsets.UTF_8) : null;
        var key = OpenSSHPrivateKeyUtil.parsePrivateKeyBlob(blob, passBytes);
        if (key == null) {
            throw invalidKey();
        }
        var type = algorithmOf(key);
        if (type == null) {
            throw invalidKey();
        }
        return type;
    }

    private static boolean startsWithMagic(byte[] blob) {
        if (blob.length < OPENSSH_MAGIC.length) {
            return false;
        }
        for (int i = 0; i < OPENSSH_MAGIC.length; i++) {
            if (blob[i] != OPENSSH_MAGIC[i]) {
                return false;
            }
        }
        return true;
    }

    private static SshKeyAlgorithm parsePem(String privateKey, @Nullable String passphrase) throws Exception {
        Object obj;
        try (var parser = new PEMParser(new StringReader(privateKey))) {
            obj = parser.readObject();
            if (obj == null) {
                throw invalidKey();
            }
            if (obj instanceof PEMEncryptedKeyPair encrypted) {
                if (passphrase == null) {
                    throw invalidKey();
                }
                var decryptor = new JcePEMDecryptorProviderBuilder().build(passphrase.toCharArray());
                obj = encrypted.decryptKeyPair(decryptor);
            }
        }
        PrivateKeyInfo info;
        if (obj instanceof PEMKeyPair pair) {
            info = pair.getPrivateKeyInfo();
        } else if (obj instanceof PrivateKeyInfo keyInfo) {
            info = keyInfo;
        } else {
            throw invalidKey();
        }
        var oid = info.getPrivateKeyAlgorithm().getAlgorithm().getId();
        var type = algorithmOfOid(oid);
        if (type == null) {
            throw invalidKey();
        }
        return type;
    }

    private static SshKeyAlgorithm algorithmOf(AsymmetricKeyParameter key) {
        if (key instanceof RSAKeyParameters || key instanceof RSAPrivateCrtKeyParameters) {
            return SshKeyAlgorithm.RSA;
        }
        if (key instanceof Ed25519PrivateKeyParameters) {
            return SshKeyAlgorithm.ED25519;
        }
        if (key instanceof Ed448PrivateKeyParameters) {
            return SshKeyAlgorithm.ED448;
        }
        if (key instanceof ECPrivateKeyParameters) {
            return SshKeyAlgorithm.ECDSA;
        }
        return null;
    }

    private static SshKeyAlgorithm algorithmOfOid(String oid) {
        return switch (oid) {
            case "1.2.840.113549.1.1.1" -> SshKeyAlgorithm.RSA;
            case "1.2.840.10045.2.1" -> SshKeyAlgorithm.ECDSA;
            case "1.3.101.112" -> SshKeyAlgorithm.ED25519;
            case "1.3.101.113" -> SshKeyAlgorithm.ED448;
            default -> null;
        };
    }

    private static BusinessException invalidKey() {
        return Errors.BAD_REQUEST.exception("Invalid SSH private key");
    }
}
