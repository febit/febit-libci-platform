/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import org.febit.libci.platform.common.security.SecretString;

import java.time.Instant;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class TokenRedactionTest {

    /**
     * One scenario across all token-carrying VOs: the plaintext token must never reach {@code toString}
     * (logs), a redaction marker must be present instead, and the owning id is still rendered.
     */
    record Case(String name, long id, BiFunction<Long, String, Object> build) {
    }

    static Stream<Case> tokenVos() {
        return Stream.of(
                new Case("BotTokenVO", 1L,
                        (id, token) -> new BotTokenVO(id, SecretString.of(token), Instant.EPOCH)),
                new Case("GitWebhookToken", 5L,
                        (id, token) -> GitWebhookToken.builder()
                                .repoId(id).token(SecretString.of(token)).tokenExpiresAt(Instant.EPOCH).build()),
                new Case("InternalToken", 9L,
                        (id, token) -> new InternalToken(id, SecretString.of(token), Instant.EPOCH)),
                new Case("RunnerTokenVO", 13L,
                        (id, token) -> RunnerTokenVO.builder()
                                .id(id).token(SecretString.of(token)).tokenExpiresAt(Instant.EPOCH).build())
        );
    }

    @ParameterizedTest
    @MethodSource("tokenVos")
    void toStringNeverLeaksPlaintextToken(Case c) {
        var secret = "secret-token-value";
        var rendered = c.build().apply(c.id(), secret).toString();
        assertThat(rendered).doesNotContain(secret);
        assertThat(rendered).contains("<redacted>");
        assertThat(rendered).contains(String.valueOf(c.id()));
    }
}
