/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth.codec;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jwt.JWTClaimsSet;
import org.febit.boot.util.Errors;
import org.febit.common.jwt.JwtCodec;
import org.febit.lang.protocol.BusinessException;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.util.ConsoleErrors;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.text.ParseException;
import java.time.Instant;
import java.util.Date;
import java.util.Objects;

/**
 * Signs the short-lived "password already verified" proof.
 * It carries no {@code sid}/{@code kind} claims, so the regular token parser rejects it as an access token.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MfaChallengeCodec {

    private static final String SUBJECT = "mfa-challenge";
    private static final String CLAIM_ACCOUNT_ID = "mfa";

    private final JwtCodec jwtCodec;

    public SecretString generate(Long accountId, Instant expireAt) {
        var claims = new JWTClaimsSet.Builder()
                .subject(SUBJECT)
                .claim(CLAIM_ACCOUNT_ID, accountId)
                .issueTime(new Date())
                .expirationTime(Date.from(expireAt))
                .build();
        try {
            return SecretString.of(jwtCodec.encode(claims));
        } catch (JOSEException e) {
            log.error("[Auth] Failed to encode mfa challenge accountId={}", accountId, e);
            throw Errors.SYSTEM.exception("Failed to encode MFA challenge for account {0}", accountId);
        }
    }

    public Long parse(SecretString token) {
        var resp = jwtCodec.decode(token.reveal());
        if (resp.isFailed()) {
            log.trace("[Auth] Invalid mfa challenge response={}", resp);
            throw expired();
        }
        try {
            var claims = Objects.requireNonNull(resp.getData());
            var accountId = claims.getLongClaim(CLAIM_ACCOUNT_ID);
            if (accountId == null) {
                throw new ParseException("Missing claim: " + CLAIM_ACCOUNT_ID, 0);
            }
            return accountId;
        } catch (ParseException | RuntimeException e) {
            log.trace("[Auth] Invalid mfa challenge claims", e);
            throw expired();
        }
    }

    private static BusinessException expired() {
        return ConsoleErrors.CONSOLE_MFA_CHALLENGE_INVALID
                .exception("Second factor challenge expired or invalid");
    }
}
