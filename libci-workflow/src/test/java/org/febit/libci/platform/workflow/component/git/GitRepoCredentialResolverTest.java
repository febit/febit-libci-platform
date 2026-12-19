/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component.git;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.common.PasswordCredential;
import org.febit.libci.platform.common.domain.common.PasswordPlainCredential;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.workflow.repository.GitRepoRepo;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitRepoCredentialResolverTest {

    @Mock
    private GitRepoRepo gitRepoRepo;
    @Mock
    private StoredValueCipher cipher;

    @InjectMocks
    private GitRepoCredentialResolver resolver;

    private static PasswordCredential credential(CipherBlob blob, CryptoKeyRef key) {
        return new PasswordCredential(key, "alice", blob);
    }

    @Test
    void resolve_repoNotFound_returnsNull() {
        var repoId = 9999L;
        when(gitRepoRepo.find(repoId)).thenReturn(null);

        assertNull(resolver.resolve(repoId));
    }

    @Test
    void resolve_noPasswordCredential_returnsNull() {
        var repoId = 9999L;
        var po = new GitRepoPO();
        when(gitRepoRepo.find(repoId)).thenReturn(po);

        assertNull(resolver.resolve(repoId));
    }

    @Test
    void resolve_decryptsAndReturnsPlainCredential() throws CryptoException {
        var repoId = 9999L;
        var po = new GitRepoPO();
        var blob = mock(CipherBlob.class);
        var key = mock(CryptoKeyRef.class);
        var stored = credential(blob, key);
        po.setPasswordCredential(stored);
        when(gitRepoRepo.find(repoId)).thenReturn(po);
        doReturn(new PasswordPlainCredential("alice", SecretString.of("s3cret")))
                .when(cipher).decryptNullable(stored);

        var result = resolver.resolve(repoId);

        assertNotNull(result);
        assertEquals("alice", result.username());
        assertEquals("s3cret", result.password().reveal());
    }

    @Test
    void resolve_decryptFailure_throwsIllegalState() throws CryptoException {
        var repoId = 9999L;
        var po = new GitRepoPO();
        var blob = mock(CipherBlob.class);
        var key = mock(CryptoKeyRef.class);
        var stored = credential(blob, key);
        po.setPasswordCredential(stored);
        when(gitRepoRepo.find(repoId)).thenReturn(po);
        doThrow(new CryptoException("boom")).when(cipher).decryptNullable(stored);

        assertThatThrownBy(() -> resolver.resolve(repoId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to decrypt git-repo credential");
    }
}
