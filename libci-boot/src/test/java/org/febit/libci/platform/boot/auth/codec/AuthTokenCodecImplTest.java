/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth.codec;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jwt.JWTClaimsSet;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.febit.common.jwt.JwtCodec;
import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.AuthAttrs;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.security.SecretString;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthTokenCodecImplTest {

    private final JwtCodec jwtCodec = mock(JwtCodec.class);
    private final AuthTokenCodecImpl codec = new AuthTokenCodecImpl(jwtCodec);

    private static AppAuth sampleAuth() {
        return AppAuthImpl.builder()
                .sid(7L)
                .identifier("runner:7")
                .kind(SubjectKind.RUNNER)
                .build();
    }

    @Test
    void generateDelegatesToJwtCodecAndCarriesClaims() throws Exception {
        when(jwtCodec.encode(any())).thenReturn("signed-token");
        var expireAt = Instant.now().plusSeconds(60);

        var token = codec.generate(sampleAuth(), expireAt);

        assertEquals("signed-token", token.reveal());
        var claims = ArgumentCaptor.forClass(JWTClaimsSet.class);
        verify(jwtCodec).encode(claims.capture());
        var captured = claims.getValue();
        assertEquals("runner:7", captured.getSubject());
        assertEquals(7L, captured.getLongClaim("sid"));
        assertEquals("RUNNER", captured.getStringClaim("kind"));
        assertNotNull(captured.getExpirationTime());
    }

    @Test
    void generatePropagatesEncodingFailure() throws Exception {
        when(jwtCodec.encode(any())).thenThrow(new JOSEException("boom"));

        assertThrows(RuntimeException.class, () -> codec.generate(sampleAuth(), Instant.now().plusSeconds(60)));
    }

    @Test
    void generateRejectsExternalSubject() {
        var auth = AppAuthImpl.builder()
                .sid(7L)
                .identifier("external:alice")
                .kind(SubjectKind.EXTERNAL)
                .build();

        assertThatThrownBy(() -> codec.generate(auth, Instant.now().plusSeconds(60)))
                .hasMessageContaining("EXTERNAL");
    }

    @Test
    void parseReturnsAppAuthFromValidClaims() {
        var expireAt = Instant.now().plusSeconds(60).truncatedTo(ChronoUnit.SECONDS);
        var claims = new JWTClaimsSet.Builder()
                .subject("runner:7")
                .claim("sid", 7L)
                .claim("kind", "RUNNER")
                .expirationTime(Date.from(expireAt))
                .build();
        when(jwtCodec.decode("tok")).thenReturn(IResponse.ok(claims));

        var auth = codec.parse(SecretString.of("tok"));

        assertEquals(7L, auth.sid());
        assertEquals("runner:7", auth.identifier());
        assertEquals(SubjectKind.RUNNER, auth.kind());
        assertEquals(expireAt, auth.expireAt());
    }

    @Test
    void parseRebuildsLegacyAccountSubjectFromSid() {
        var claims = new JWTClaimsSet.Builder()
                .subject("alice")
                .claim("sid", 7L)
                .claim("kind", "USER")
                .build();
        when(jwtCodec.decode("tok")).thenReturn(IResponse.ok(claims));

        assertEquals("user:7", codec.parse(SecretString.of("tok")).identifier());
    }

    @Test
    void parseRebuildsGitRepoFromAttrs() {
        var repoId = Long.valueOf("9101");
        var claims = new JWTClaimsSet.Builder()
                .subject("repo:" + repoId)
                .claim("sid", 7L)
                .claim("kind", "GIT_WEBHOOK")
                .claim("attrs", Map.of("gitrepo", repoId.toString()))
                .build();
        when(jwtCodec.decode("tok")).thenReturn(IResponse.ok(claims));

        assertEquals("git_webhook:" + repoId, codec.parse(SecretString.of("tok")).identifier());
    }

    @Test
    void parseKeepsSentinelLabel() {
        var claims = new JWTClaimsSet.Builder()
                .subject("user:system")
                .claim("sid", -2L)
                .claim("kind", "USER")
                .build();
        when(jwtCodec.decode("tok")).thenReturn(IResponse.ok(claims));

        assertEquals("user:system", codec.parse(SecretString.of("tok")).identifier());
    }

    @Test
    void parseRejectsInvalidTokenWithoutLeakingDetail() {
        when(jwtCodec.decode("bad")).thenReturn(IResponse.failed(401, "INVALID_TOKEN", "tampered"));

        assertThatThrownBy(() -> codec.parse(SecretString.of("bad")))
                .hasMessageContaining("Invalid token");
    }

    @Test
    void parseRejectsMissingRequiredClaim() {
        var claims = new JWTClaimsSet.Builder()
                .claim("sid", 7L)
                .claim("kind", "RUNNER")
                .build();
        when(jwtCodec.decode("tok")).thenReturn(IResponse.ok(claims));

        assertThatThrownBy(() -> codec.parse(SecretString.of("tok")))
                .hasMessageContaining("Invalid token");
    }

    @Test
    void parseRejectsUnknownSubjectKind() {
        var claims = new JWTClaimsSet.Builder()
                .subject("runner:7")
                .claim("sid", 7L)
                .claim("kind", "GHOST")
                .build();
        when(jwtCodec.decode("tok")).thenReturn(IResponse.ok(claims));

        assertThatThrownBy(() -> codec.parse(SecretString.of("tok")))
                .hasMessageContaining("Invalid token");
    }

    @Test
    void parseRejectsClaimWithWrongTypeWithoutLeakingDetail() {
        var claims = new JWTClaimsSet.Builder()
                .subject("runner:7")
                .claim("sid", "not-a-number")
                .claim("kind", "RUNNER")
                .build();
        when(jwtCodec.decode("tok")).thenReturn(IResponse.ok(claims));

        assertThatThrownBy(() -> codec.parse(SecretString.of("tok")))
                .hasMessageContaining("Invalid token");
    }

    @Test
    void generateCarriesAttrsClaimWhenPresent() throws Exception {
        when(jwtCodec.encode(any())).thenReturn("signed-token");
        var auth = AppAuthImpl.builder()
                .sid(7L)
                .identifier("git_webhook:9101")
                .kind(SubjectKind.GIT_WEBHOOK)
                .attrs(AuthAttrs.builder()
                        .gitRepoId(Long.valueOf("9101"))
                        .webhookVersion(2)
                        .build())
                .build();

        codec.generate(auth, Instant.now().plusSeconds(60));

        var claims = ArgumentCaptor.forClass(JWTClaimsSet.class);
        verify(jwtCodec).encode(claims.capture());
        var attrs = claims.getValue().getClaim("attrs");
        // Pin wire names: AuthAttrs ride in JWT claims under short keys.
        assertThat(attrs)
                .asInstanceOf(InstanceOfAssertFactories.MAP)
                .containsEntry("gitrepo", 9101L)
                .containsEntry("wv", 2);
    }

    @Test
    void signingKeyIdOfReadsKidFromTokenHeader() {
        var header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"ES256\",\"kid\":\"es1\"}".getBytes(StandardCharsets.UTF_8));
        var payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"x\"}".getBytes(StandardCharsets.UTF_8));

        assertEquals("es1", codec.signingKeyIdOf(SecretString.of(header + "." + payload + ".sig")));
    }

    @Test
    void signingKeyIdOfReturnsNullForMalformedToken() {
        assertNull(codec.signingKeyIdOf(SecretString.of("not-a-jwt")));
    }
}
