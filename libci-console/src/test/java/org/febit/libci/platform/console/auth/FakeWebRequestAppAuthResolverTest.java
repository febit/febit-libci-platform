/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.repository.AccountRepo;
import org.febit.libci.platform.jmodel.po.AccountPO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FakeWebRequestAppAuthResolverTest {

    @Mock
    private AccountRepo accountRepo;

    @InjectMocks
    private FakeWebRequestAppAuthResolver resolver;

    private static AccountPO account(long id, String username) {
        var po = new AccountPO();
        po.setId(id);
        po.setUsername(username);
        po.setDisplayName("Alice");
        po.setKind(AccountKind.USER);
        return po;
    }

    @Test
    void resolve_ignoresMissingOrForeignTokens() {
        assertThat(resolver.resolve((SecretString) null)).isEmpty();
        assertThat(resolver.resolve(SecretString.of("Bearer abc"))).isEmpty();
        assertThat(resolver.resolve(SecretString.of("fake alice"))).isEmpty();
    }

    @Test
    void resolve_mapsFakeTokenToAccount() {
        when(accountRepo.findValidByUsername("alice")).thenReturn(account(7L, "alice"));

        var auth = resolver.resolve(SecretString.of("Fake alice")).orElseThrow();

        assertEquals(7L, auth.sid());
        assertEquals(SubjectKind.USER, auth.kind());
        assertEquals("user:7", auth.identifier());
        assertEquals("Alice", auth.displayName());
    }

    @Test
    void resolve_rejectsUnknownAccount() {
        when(accountRepo.findValidByUsername("ghost")).thenReturn(null);

        var ex = assertThrows(RuntimeException.class, () -> resolver.resolve(SecretString.of("Fake ghost")));

        assertThat(ex).hasMessageContaining("ghost");
    }

    @Test
    void resolve_readsAuthorizationHeader() {
        var request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Fake alice");
        when(accountRepo.findValidByUsername("alice")).thenReturn(account(7L, "alice"));

        var auth = resolver.resolve(new ServletWebRequest(request)).orElseThrow();

        assertEquals(7L, auth.sid());
    }

    @Test
    void resolve_headerWithoutFakePrefixIsIgnored() {
        var request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer abc");

        assertThat(resolver.resolve(new ServletWebRequest(request))).isEmpty();
    }
}
