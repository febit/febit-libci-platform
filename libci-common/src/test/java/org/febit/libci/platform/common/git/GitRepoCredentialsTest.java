/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.git;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.common.PasswordPlainCredential;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.jmodel.po.GitRepoPO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GitRepoCredentialsTest {

    @Test
    void nullPoReturnsNullWithoutTouchingCipher() {
        var cipher = mock(StoredValueCipher.class);

        assertThat(GitRepoCredentials.decrypt(cipher, null)).isNull();
        verifyNoInteractions(cipher);
    }

    @Test
    void cryptoFailureBecomesIllegalState() throws CryptoException {
        var cipher = mock(StoredValueCipher.class);
        var cause = new CryptoException("bad key");
        when(cipher.decryptNullable(any())).thenThrow(cause);

        assertThatThrownBy(() -> GitRepoCredentials.decrypt(cipher, new GitRepoPO()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to decrypt git-repo credential")
                .hasCause(cause);
    }

    @Test
    void returnsDecryptedCredential() throws CryptoException {
        var cipher = mock(StoredValueCipher.class);
        var expected = new PasswordPlainCredential("alice", SecretString.of("secret"));
        when(cipher.decryptNullable(any())).thenReturn(expected);

        assertThat(GitRepoCredentials.decrypt(cipher, new GitRepoPO())).isSameAs(expected);
    }
}
