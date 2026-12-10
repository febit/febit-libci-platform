/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.jmodel.po.AccountPO;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class AppAuthImplTest {

    private static final Long REPO_ID = 9101L;

    @TableTest("""
            Scenario | id | kind   | expectIdentifier
            runner   | 3  | RUNNER | runner:3
            bot      | 4  | BOT    | bot:4
            internal    | 5  | INTERNAL  | internal:5
            """)
    void buildsSystemIdentities(String id, SubjectKind kind, String expectIdentifier) {
        var sid = Long.valueOf(id);
        var auth = switch (kind) {
            case RUNNER -> AppAuthImpl.ofRunner(sid);
            case BOT -> AppAuthImpl.ofBot(sid);
            case INTERNAL -> AppAuthImpl.ofInternal(sid);
            default -> throw new IllegalArgumentException(kind.name());
        };

        assertThat(auth.sid()).as("sid of %s", kind).isEqualTo(sid);
        assertThat(auth.kind()).as("kind of %s", kind).isEqualTo(kind);
        assertThat(auth.identifier()).as("identifier of %s", kind).isEqualTo(expectIdentifier);
        assertThat(auth.displayName()).as("displayName of %s", kind).isNull();
        assertThat(auth.attrs()).as("attrs of %s", kind).isNull();
    }

    @Test
    void customizerMayOverrideBuilderState() {
        var auth = AppAuthImpl.ofRunner(3L, b -> b
                .displayName("runner-3")
                .identifier("custom"));

        assertEquals("runner-3", auth.displayName());
        assertEquals("custom", auth.identifier());
        assertEquals(SubjectKind.RUNNER, auth.kind());
    }

    @Test
    void botAndInternalAcceptCustomizer() {
        assertEquals("bot-4", AppAuthImpl.ofBot(4L, b -> b.displayName("bot-4")).displayName());
        assertEquals("internal-5", AppAuthImpl.ofInternal(5L, b -> b.displayName("internal-5")).displayName());
    }

    @Test
    void webhookCarriesRepoAttrs() {
        var auth = AppAuthImpl.ofGitWebhook(REPO_ID, 61L, 2, 88L);

        assertEquals(61L, auth.sid());
        assertEquals(SubjectKind.GIT_WEBHOOK, auth.kind());
        assertEquals("git_webhook:" + REPO_ID, auth.identifier());
        assertEquals(REPO_ID, auth.attrs().gitRepoId());
        assertEquals(2, auth.attrs().webhookVersion());
        assertEquals(88L, auth.attrs().credentialId());
    }

    @Test
    void copyOfPreservesEveryField() {
        var expireAt = Instant.now().plusSeconds(60);
        var source = AppAuthImpl.ofRunner(3L, b -> b
                .displayName("runner-3")
                .attrs(AuthAttrs.builder().build())
                .expireAt(expireAt));

        var copy = AppAuthImpl.copyOf(source);

        assertThat(copy).isNotSameAs(source).isEqualTo(source);
        assertEquals(expireAt, copy.expireAt());
    }

    @Test
    void fromAccountPo() {
        var po = new AccountPO();
        po.setId(7L);
        po.setUsername("alice");
        po.setDisplayName("Alice");
        po.setKind(AccountKind.USER);

        var auth = AppAuthImpl.of(po);

        assertEquals(7L, auth.sid());
        assertEquals("user:7", auth.identifier());
        assertEquals("Alice", auth.displayName());
        assertEquals(SubjectKind.USER, auth.kind());
        assertEquals(AuthAttrs.empty(), auth.attrs());
    }

    @Test
    void fromBotAccountPoUsesBotScope() {
        var po = new AccountPO();
        po.setId(8L);
        po.setUsername("robot");
        po.setDisplayName("Robot");
        po.setKind(AccountKind.BOT);

        assertEquals("bot:8", AppAuthImpl.of(po).identifier());
    }

    @Test
    void identifierIsRequired() {
        assertThrows(NullPointerException.class, () -> AppAuthImpl.builder()
                .sid(7L)
                .kind(SubjectKind.USER)
                .build());
    }
}
