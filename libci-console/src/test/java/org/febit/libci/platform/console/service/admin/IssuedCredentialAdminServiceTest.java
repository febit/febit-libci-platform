/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service.admin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.credential.IssuedCredentialUsageReader;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.AuthAttrs;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.assembler.IssuedCredentialAssembler;
import org.febit.libci.platform.console.model.iam.IssuedCredentialAdminVO;
import org.febit.libci.platform.console.model.iam.IssuedCredentialTokenForm;
import org.febit.libci.platform.console.repository.IssuedCredentialRepo;
import org.febit.libci.platform.jmodel.po.IssuedCredentialPO;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IssuedCredentialAdminServiceTest {

    @Mock
    private IssuedCredentialRepo repo;
    @Mock
    private IssuedCredentialAssembler issuedCredentialAssembler;
    @Mock
    private ObjectProvider<IssuedCredentialUsageReader> usageReader;
    @Mock
    private AuthTokenCodec tokenCodec;

    @InjectMocks
    private IssuedCredentialAdminService service;

    @Test
    void findByTokenReturnsNullWithoutCredentialId() {
        when(tokenCodec.parse(any())).thenReturn(auth(AuthAttrs.empty()));

        assertNull(service.findByToken(form()));
        verify(repo, never()).findById(anyLong());
    }

    @Test
    void findByTokenReturnsNullWhenCredentialMissing() {
        when(tokenCodec.parse(any())).thenReturn(auth(AuthAttrs.builder().credentialId(7L).build()));
        when(repo.findById(7L)).thenReturn(null);

        assertNull(service.findByToken(form()));
    }

    @Test
    void findByTokenAssemblesCredential() {
        var po = new IssuedCredentialPO();
        po.setId(7L);
        var vo = new IssuedCredentialAdminVO();
        when(tokenCodec.parse(any())).thenReturn(auth(AuthAttrs.builder().credentialId(7L).build()));
        when(repo.findById(7L)).thenReturn(po);
        when(issuedCredentialAssembler.adminVO(po)).thenReturn(vo);

        assertSame(vo, service.findByToken(form()));
    }

    private static IssuedCredentialTokenForm form() {
        var form = new IssuedCredentialTokenForm();
        form.setToken(SecretString.of("token"));
        return form;
    }

    private static AppAuthImpl auth(AuthAttrs attrs) {
        return AppAuthImpl.builder()
                .sid(1L)
                .identifier("user:1")
                .kind(SubjectKind.USER)
                .attrs(attrs)
                .build();
    }
}
