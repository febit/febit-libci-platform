/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.GitInstanceOauthCredential;
import org.febit.libci.platform.console.config.SiteProps;
import org.febit.libci.platform.console.repository.dao.GitInstanceDao;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(MockitoExtension.class)
class GitInstanceAssemblerTest {

    @Mock
    private GitInstanceDao dao;

    @Test
    void adminVoExposesSystemDerivedRedirectUri() {
        var siteProps = new SiteProps(
                "http://api.internal:8082", "https://ci.example.com", "http://gateway:8064");
        var assembler = new GitInstanceAssembler(dao, siteProps);
        var po = new GitInstancePO();
        po.setId(1L);
        po.setKind(GitInstanceKind.GITEA_CE);
        po.setOauthCredential(new GitInstanceOauthCredential(
                new CryptoKeyRef("git-instance", "v1"), "client-id", new CipherBlob("iv", "ct")));

        var vo = assembler.adminVO(po);

        assertEquals("https://ci.example.com/-/oauth/gitea/callback", vo.getOauthCredential().redirectUri());
    }
}
