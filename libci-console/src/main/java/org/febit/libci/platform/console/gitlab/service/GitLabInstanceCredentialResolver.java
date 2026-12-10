/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.service;

import org.apache.commons.lang3.StringUtils;
import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.WithCryptoKeyRef;
import org.febit.libci.platform.common.domain.git.GitInstanceOauthCredential;
import org.febit.libci.platform.common.security.SecretString;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Service
@lombok.RequiredArgsConstructor
@Slf4j
public class GitLabInstanceCredentialResolver {

    private final StoredValueCipher cipher;

    public SecretString requireClientSecret(@Nullable GitInstanceOauthCredential oauth) {
        Errors.BAD_REQUEST.whenNull(oauth, "quickLinkConfig.oauth is required");
        Errors.BAD_REQUEST.whenFalse(
                StringUtils.isNotBlank(oauth.clientId()),
                "quickLinkConfig.oauth.clientId is required"
        );
        Errors.BAD_REQUEST.whenNull(oauth.clientSecret(), "quickLinkConfig.oauth.clientSecret is required");
        return decrypt(oauth, oauth.clientSecret(), "oauth client secret");
    }

    private SecretString decrypt(WithCryptoKeyRef holder,
                                 @Nullable CipherBlob blob, String target) {
        try {
            return SecretString.of(cipher.decryptUtf8(holder, blob));
        } catch (CryptoException e) {
            log.error("[GitLab] Failed to decrypt gitlab {}", target, e);
            throw new IllegalStateException("Failed to decrypt gitlab " + target, e);
        }
    }
}
