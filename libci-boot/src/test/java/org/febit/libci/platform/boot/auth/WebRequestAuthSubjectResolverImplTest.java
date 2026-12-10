/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth;

import org.junit.jupiter.api.Test;
import org.springframework.web.context.request.WebRequest;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.auth.WebRequestAppAuthResolver;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WebRequestAuthSubjectResolverImplTest {

    @Test
    void returnsFirstResolvedSubject() {
        var r1 = mock(WebRequestAppAuthResolver.class);
        var r2 = mock(WebRequestAppAuthResolver.class);
        var resolver = new WebRequestAuthSubjectResolverImpl(List.of(r1, r2));
        var request = mock(WebRequest.class);
        var auth = AppAuthImpl.ofRunner(1L);
        when(r1.resolve(request)).thenReturn(Optional.empty());
        when(r2.resolve(request)).thenReturn(Optional.of(auth));

        assertThat(resolver.resolveAuth(request)).contains(auth);
    }

    @Test
    void fallsBackToAnonymousWhenNoResolverMatches() {
        var r1 = mock(WebRequestAppAuthResolver.class);
        var r2 = mock(WebRequestAppAuthResolver.class);
        var resolver = new WebRequestAuthSubjectResolverImpl(List.of(r1, r2));
        var request = mock(WebRequest.class);
        when(r1.resolve(request)).thenReturn(Optional.empty());
        when(r2.resolve(request)).thenReturn(Optional.empty());

        assertThat(resolver.resolveAuth(request)).contains(Auths.ANONYMOUS);
    }
}
