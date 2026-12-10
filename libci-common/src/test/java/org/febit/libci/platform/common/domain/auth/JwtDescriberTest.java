/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.security.SecretString;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class JwtDescriberTest {

    @TableTest("""
            Scenario           | token                                  | expectParts | expectPayloadLen | expectHeader
            null token         |                                        | 0           |                  |
            empty token        | ""                                     | 0           |                  |
            valid jwt          | eyJhbGciOiJIUzI1NiJ9.payload.signature | 3           | 7                | '{"alg":"HS256"}'
            two parts opaque   | header.payload                         | 2           |                  |
            undecodable header | !!!.payload.signature                  | 3           | 7                |
            """)
    void describes(String token, int expectParts, Integer expectPayloadLen, String expectHeader) {
        var d = JwtDescriber.describe(SecretString.ofNullable(token));
        assertThat(d.parts()).as("token=%s", token).isEqualTo(expectParts);
        assertThat(d.tokenLen()).as("token=%s", token).isEqualTo(token == null ? 0 : token.length());
        assertThat(d.payloadLen()).as("token=%s", token).isEqualTo(expectPayloadLen);
        assertThat(d.header()).as("token=%s", token).isEqualTo(expectHeader);
    }

    @Test
    void abbreviatesLongHeader() {
        var headerJson = "x".repeat(150);
        var encoded = Base64.getUrlEncoder().encodeToString(headerJson.getBytes());
        var d = JwtDescriber.describe(SecretString.of(encoded + ".payload.signature"));
        assertThat(d.header()).hasSize(99).endsWith("...");
    }
}
