/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth.codec;

import com.nimbusds.jwt.JWTClaimsSet;
import org.febit.common.jwt.JwtCodec;
import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.febit.libci.platform.common.security.SecretString;

import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.febit.libci.platform.test.support.BusinessExceptionAssertions.assertBusinessFailure;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MfaChallengeCodecTest {

    private final JwtCodec jwtCodec = mock(JwtCodec.class);
    private final MfaChallengeCodec codec = new MfaChallengeCodec(jwtCodec);

    @Test
    void generateEncodesMfaClaim() throws Exception {
        when(jwtCodec.encode(any())).thenReturn("signed");
        var expireAt = Instant.now().plusSeconds(60);

        var token = codec.generate(42L, expireAt);

        assertThat(token.reveal()).isEqualTo("signed");
        var claims = ArgumentCaptor.forClass(JWTClaimsSet.class);
        verify(jwtCodec).encode(claims.capture());
        assertThat(claims.getValue().getSubject()).isEqualTo("mfa-challenge");
        assertThat(claims.getValue().getLongClaim("mfa")).isEqualTo(42L);
        assertThat(claims.getValue().getExpirationTime()).isEqualTo(Date.from(expireAt));
    }

    @Test
    void parseRoundTripsAccountId() {
        var claims = new JWTClaimsSet.Builder()
                .subject("mfa-challenge")
                .claim("mfa", 42L)
                .build();
        when(jwtCodec.decode("tok")).thenReturn(IResponse.ok(claims));

        assertThat(codec.parse(SecretString.of("tok"))).isEqualTo(42L);
    }

    @Test
    void parseRejectsFailedDecodeAsChallengeInvalid() {
        when(jwtCodec.decode("bad")).thenReturn(IResponse.failed(401, "INVALID", "x"));

        assertBusinessFailure("CONSOLE_MFA_CHALLENGE_INVALID", () -> codec.parse(SecretString.of("bad")));
    }

    @Test
    void parseRejectsMissingMfaClaim() {
        var claims = new JWTClaimsSet.Builder().subject("mfa-challenge").build();
        when(jwtCodec.decode("tok")).thenReturn(IResponse.ok(claims));

        assertThatThrownBy(() -> codec.parse(SecretString.of("tok")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("challenge");
    }
}
