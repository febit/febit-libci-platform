/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth.codec;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.febit.boot.util.AuthErrors;
import org.febit.boot.util.Errors;
import org.febit.common.jwt.JwtCodec;
import org.febit.lang.jackson.JacksonUtils;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.AuthAttrs;
import org.febit.libci.platform.common.domain.auth.JwtDescriber;
import org.febit.libci.platform.common.domain.auth.SubjectIds;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.security.SecretString;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.text.ParseException;
import java.time.Instant;
import java.util.Date;
import java.util.Objects;

import static org.febit.lang.util.Defaults.nvl;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class AuthTokenCodecImpl implements AuthTokenCodec {

    private static final String CLAIM_SID = "sid";
    private static final String CLAIM_KIND = "kind";
    private static final String CLAIM_ATTRS = "attrs";
    private static final String INVALID_TOKEN_MESSAGE = "Invalid token";

    private final JwtCodec jwtCodec;

    private static AppAuthImpl toAuth(JWTClaimsSet claims) throws ParseException {
        var subject = claims.getSubject();
        var sid = claims.getLongClaim(CLAIM_SID);
        var kind = SubjectKind.of(claims.getStringClaim(CLAIM_KIND));
        Objects.requireNonNull(subject, "Missing jwt claim: subject");
        Objects.requireNonNull(sid, "Missing jwt claim: " + CLAIM_SID);

        var attrs = nvl(JacksonUtils.to(
                claims.getClaim(CLAIM_ATTRS),
                AuthAttrs.class
        ), AuthAttrs::empty);
        var expirationTime = claims.getExpirationTime();

        return AppAuthImpl.builder()
                .sid(sid)
                .kind(kind)
                .identifier(rebuildIdentifier(kind, sid, attrs, subject))
                .attrs(attrs)
                .expireAt(expirationTime == null ? null : expirationTime.toInstant())
                .build();
    }

    private static String rebuildIdentifier(SubjectKind kind, long sid, AuthAttrs attrs, String legacySubject) {
        if (sid < 0) {
            return legacySubject;
        }
        if (kind == SubjectKind.GIT_WEBHOOK) {
            var repoId = attrs.gitRepoId();
            return repoId == null ? legacySubject : SubjectIds.of(SubjectKind.GIT_WEBHOOK, repoId.toString());
        }
        return SubjectIds.of(kind, sid);
    }

    private static JWTClaimsSet toJwtClaimsSet(AppAuth auth, Instant expireAt) {
        var builder = new JWTClaimsSet.Builder()
                .subject(auth.identifier())
                .claim(CLAIM_SID, auth.sid())
                .claim(CLAIM_KIND, auth.kind().name())
                .issueTime(new Date())
                .expirationTime(Date.from(expireAt));
        if (auth.attrs() != null) {
            builder.claim(CLAIM_ATTRS, JacksonUtils.toNamedMap(auth.attrs()));
        }
        return builder.build();
    }

    @Override
    public SecretString generate(AppAuth auth, Instant expireAt) {
        if (auth.kind() == SubjectKind.EXTERNAL) {
            throw Errors.ILLEGAL_ARG.exception("Cannot issue an auth token for an EXTERNAL subject");
        }
        var claims = toJwtClaimsSet(auth, expireAt);
        try {
            return SecretString.of(jwtCodec.encode(claims));
        } catch (JOSEException e) {
            log.error("[Auth] Failed to encode jwt token auth={}", auth, e);
            throw Errors.SYSTEM.exception("Failed to encode jwt token");
        }
    }

    @Override
    public AppAuth parse(SecretString token) {
        var resp = jwtCodec.decode(token.reveal());
        if (resp.isFailed()) {
            // Never echo the real decode error to the caller.
            log.warn("[Auth] Invalid jwt token response={}", resp);
            throw AuthErrors.INVALID_TOKEN
                    .exception(INVALID_TOKEN_MESSAGE);
        }

        try {
            var payload = Objects.requireNonNull(resp.getData());
            return toAuth(payload);
        } catch (ParseException | RuntimeException e) {
            log.trace("[Auth] Rejected jwt token with invalid claims, metadata={}", JwtDescriber.describe(token), e);
            throw AuthErrors.INVALID_TOKEN
                    .exception(INVALID_TOKEN_MESSAGE);
        }
    }

    @Override
    @Nullable
    public String signingKeyIdOf(SecretString token) {
        try {
            return SignedJWT.parse(token.reveal()).getHeader().getKeyID();
        } catch (ParseException e) {
            log.warn("[Auth] Failed to read signing key id from token", e);
            return null;
        }
    }
}
