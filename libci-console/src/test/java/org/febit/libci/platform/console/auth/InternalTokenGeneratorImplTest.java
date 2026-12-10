/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.config.InternalTokensProps;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InternalTokenGeneratorImplTest {

    private final AuthTokenCodec tokenCodec = mock(AuthTokenCodec.class);

    @Test
    void forInternalBuildsInternalScopedToken() {
        var props = new InternalTokensProps(600, null);
        var generator = new InternalTokenGeneratorImpl(tokenCodec, props);
        when(tokenCodec.generate(any(), any())).thenReturn(SecretString.of("tok"));

        var vo = generator.forInternal();

        assertEquals(Auths.SERVICE_ID, vo.id());
        assertEquals("tok", vo.token().reveal());
        var expire = vo.tokenExpiresAt();
        assertThat(expire).isAfter(Instant.now().plusSeconds(580));
        assertThat(expire).isBefore(Instant.now().plusSeconds(620));
    }
}
