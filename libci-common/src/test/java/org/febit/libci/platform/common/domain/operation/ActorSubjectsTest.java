/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.operation;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.auth.SubjectIds;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class ActorSubjectsTest {

    private static Actor actor(ActorType type, String identifier) {
        return new ActorImpl(type, identifier, null);
    }

    @Test
    void roundTripsTypeAndIdentity() {
        var decoded = Actors.decode(Actors.encode(actor(ActorType.BOT, "bot:101")));

        assertNotNull(decoded);
        assertEquals(ActorType.BOT, decoded.type());
        assertEquals("bot:101", decoded.identifier());
    }

    @Test
    void roundTripsSentinelTypesWithoutIdentity() {
        var system = Actors.decode(Actors.encode(new ActorImpl(ActorType.SYSTEM, null, null)));
        assertNotNull(system);
        assertEquals(ActorType.SYSTEM, system.type());
        assertNull(system.identifier());

        var anonymous = Actors.decode(Actors.encode(new ActorImpl(ActorType.ANONYMOUS, null, null)));
        assertNotNull(anonymous);
        assertEquals(ActorType.ANONYMOUS, anonymous.type());
        assertNull(anonymous.identifier());
    }

    @Test
    void discardsMissingIdentityForOrdinaryType() {
        assertNull(Actors.decode(Actors.encode(new ActorImpl(ActorType.USER, null, null))));
    }

    @Test
    void carriesTheSourceIp() {
        var withIp = new ActorImpl(ActorType.USER, "user:7", "203.0.113.7");

        var decoded = Actors.decode(Actors.encode(withIp));

        assertNotNull(decoded);
        assertEquals("203.0.113.7", decoded.sourceIp());
    }

    @Test
    void keepsAnExternalLoginAsIs() {
        var decoded = Actors.decode(Actors.encode(actor(ActorType.EXTERNAL, "external:octocat")));

        assertNotNull(decoded);
        assertEquals("external:octocat", decoded.identifier());
        assertNull(decoded.accountId());
    }

    @Test
    void discardsIdentityThatContradictsTheCarriedType() {
        assertNull(Actors.decode(Actors.encode(actor(ActorType.USER, "external:octocat"))));
        assertNull(Actors.decode(Actors.encode(actor(ActorType.EXTERNAL, "user:7"))));
    }

    @Test
    void encodesToUrlSafeValue() {
        assertThat(Actors.encode(actor(ActorType.USER, "user:201")))
                .matches("[A-Za-z0-9_-]+");
    }

    @Test
    void capsIdentityToColumnLength() {
        var encoded = Actors.encode(actor(ActorType.USER, "user:" + "1".repeat(SubjectIds.MAX_LENGTH)));

        var decoded = Actors.decode(encoded);

        assertNotNull(decoded);
        assertEquals(SubjectIds.MAX_LENGTH, decoded.identifier().length());
    }

    @TableTest("""
            Scenario      | header
            null header   |
            empty header  | ""
            blank header  | "   "
            """)
    void discardsAbsentHeader(String header) {
        assertNull(Actors.decode(header));
    }

    @Test
    void discardsMalformedHeader() {
        assertNull(Actors.decode("not-base64!!"));
        assertNull(Actors.decode(encodeJson("{}")));
        assertNull(Actors.decode(encodeJson("{\"type\":\"USER\",\"identifier\":\"  \"}")));
        assertNull(Actors.decode(encodeJson("{\"type\":\"RUNNER\",\"identifier\":\"runner:3\"}")));
    }

    private static String encodeJson(String json) {
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}
