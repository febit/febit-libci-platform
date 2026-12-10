/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.common.PasswordCredential;
import org.febit.libci.platform.common.domain.common.SshKeyAlgorithm;
import org.febit.libci.platform.common.domain.common.SshKeyCredential;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.console.model.git.GitRepoVO;
import org.febit.libci.platform.console.repository.dao.GitRepoDao;
import org.febit.libci.platform.jmodel.po.GitRepoPO;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class GitRepoAssemblerTest {

    @Mock
    private GitRepoDao dao;
    @Mock
    private GitInstanceAssembler gitInstanceAssembler;
    @Mock
    private ProjectAssembler projectAssembler;

    @InjectMocks
    private GitRepoAssembler assembler;

    @Test
    void absentCredentialsAssembleToNull() {
        var po = new GitRepoPO();

        assertNull(assembler.sshCredentialVO(po));
        assertNull(assembler.passwordCredentialVO(po));

        var vo = GitRepoVO.of(po);
        assertNull(vo.getSshKeyCredential());
        assertNull(vo.getPasswordCredential());
    }

    @Test
    void existingSshCredentialProjectsKnownType() {
        var po = new GitRepoPO();
        po.setSshKeyCredential(new SshKeyCredential(keyRef(), blob(), null, SshKeyAlgorithm.RSA));

        var vo = assembler.sshCredentialVO(po);

        assertNotNull(vo);
        assertEquals(SshKeyAlgorithm.RSA, vo.getType());
    }

    @Test
    void existingSshCredentialWithUnknownTypeIsStillConfigured() {
        var po = new GitRepoPO();
        po.setSshKeyCredential(new SshKeyCredential(keyRef(), blob(), null, null));

        var vo = assembler.sshCredentialVO(po);

        assertNotNull(vo);
        assertNull(vo.getType());
    }

    @Test
    void existingPasswordCredentialProjectsUsernameAndTimestamps() {
        var issuedAt = Instant.parse("2026-01-01T00:00:00Z");
        var expiresAt = Instant.parse("2027-01-01T00:00:00Z");
        var po = new GitRepoPO();
        po.setPasswordCredential(new PasswordCredential(keyRef(), "bot", blob(), issuedAt, expiresAt));

        var vo = assembler.passwordCredentialVO(po);

        assertNotNull(vo);
        assertEquals("bot", vo.getUsername());
        assertEquals(issuedAt, vo.getIssuedAt());
        assertEquals(expiresAt, vo.getExpiresAt());
    }

    private static CryptoKeyRef keyRef() {
        return new CryptoKeyRef("git-repo", "v1");
    }

    private static CipherBlob blob() {
        return new CipherBlob("iv", "ct");
    }
}
