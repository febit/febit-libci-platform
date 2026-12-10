/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.config.BotTokensProps;
import org.febit.libci.platform.console.repository.AccountRepo;
import org.febit.libci.platform.jmodel.po.AccountPO;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BotTokenGeneratorImplTest {

    @Spy
    private final BotTokensProps props = new BotTokensProps(900);

    @Mock
    private AuthTokenCodec tokenCodec;
    @Mock
    private AccountRepo accountRepo;
    @Mock
    private Audits audits;
    @Mock
    private IssuedCredentialRegistry registry;

    @InjectMocks
    private BotTokenGeneratorImpl generator;

    private static AccountPO account(long id, String username, AccountKind kind) {
        var po = new AccountPO();
        po.setId(id);
        po.setUsername(username);
        po.setKind(kind);
        po.setStatus(AccountStatus.ACTIVE);
        return po;
    }

    @Test
    void forBotIssuesTokenForBotAccount() {
        when(accountRepo.require(1L)).thenReturn(account(1L, "bot1", AccountKind.BOT));
        when(tokenCodec.generate(any(), any())).thenReturn(SecretString.of("tok"));

        var vo = generator.forBot(1L);

        assertEquals(1L, vo.id());
        assertEquals("tok", vo.token().reveal());
        assertThat(vo.tokenExpiresAt()).isAfter(Instant.now());
        var ordered = inOrder(registry, audits);
        ordered.verify(registry).register(any(), any());
        ordered.verify(audits).publishAfterCommit(any());
    }

    @Test
    void forBotFallsBackToUsernameWhenDisplayNameMissing() {
        when(accountRepo.require(1L)).thenReturn(account(1L, "bot1", AccountKind.BOT));
        when(tokenCodec.generate(any(), any())).thenReturn(SecretString.of("tok"));

        generator.forBot(1L);

        assertEquals("bot1", tokenSubject().displayName());
    }

    @Test
    void forBotCarriesAccountDisplayNameInTokenSubject() {
        var po = account(1L, "bot1", AccountKind.BOT);
        po.setDisplayName("Deploy Bot");
        when(accountRepo.require(1L)).thenReturn(po);
        when(tokenCodec.generate(any(), any())).thenReturn(SecretString.of("tok"));

        generator.forBot(1L);

        assertEquals("Deploy Bot", tokenSubject().displayName());
    }

    private AppAuth tokenSubject() {
        var captor = ArgumentCaptor.forClass(AppAuth.class);
        verify(tokenCodec).generate(captor.capture(), any());
        return captor.getValue();
    }

    @Test
    void forBotRejectsNonAuthenticatableBot() {
        var blocked = account(3L, "blocked-bot", AccountKind.BOT);
        blocked.setStatus(AccountStatus.BLOCKED);
        when(accountRepo.require(3L)).thenReturn(blocked);

        assertThatThrownBy(() -> generator.forBot(3L))
                .hasMessageContaining("cannot authenticate");
        verify(tokenCodec, never()).generate(any(), any());
        verifyNoInteractions(registry, audits);
    }

    @Test
    void forBotRejectsNonBotAccount() {
        when(accountRepo.require(2L)).thenReturn(account(2L, "user", AccountKind.USER));

        assertThatThrownBy(() -> generator.forBot(2L))
                .hasMessageContaining("not a bot account");
    }
}
