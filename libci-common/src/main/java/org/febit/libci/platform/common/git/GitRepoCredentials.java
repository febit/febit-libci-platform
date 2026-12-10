/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.git;

import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.common.PasswordPlainCredential;
import org.febit.libci.platform.jmodel.po.GitRepoPO;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

@UtilityClass
public class GitRepoCredentials {

    /**
     * Decrypt failure must stay loud: falling back to "no credential" silently degrades an authenticated remote into
     * an anonymous one.
     */
    public static @Nullable PasswordPlainCredential decrypt(StoredValueCipher cipher, @Nullable GitRepoPO po) {
        if (po == null) {
            return null;
        }
        try {
            return cipher.decryptNullable(po.getPasswordCredential());
        } catch (CryptoException e) {
            throw new IllegalStateException("Failed to decrypt git-repo credential for repoId=" + po.getId(), e);
        }
    }
}
