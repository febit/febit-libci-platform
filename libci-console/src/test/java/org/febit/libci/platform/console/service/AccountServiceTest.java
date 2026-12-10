/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.common.domain.audit.SysAuditEvent;
import org.febit.libci.platform.common.domain.audit.SysAuditType;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.web.ClientIpResolver;
import org.febit.libci.platform.console.assembler.AccountAssembler;
import org.febit.libci.platform.console.auth.AuthMetrics;
import org.febit.libci.platform.console.auth.PasswordHashEncoder;
import org.febit.libci.platform.console.auth.codec.MfaChallengeCodec;
import org.febit.libci.platform.console.config.UserLoginProps;
import org.febit.libci.platform.console.model.account.AccountVO;
import org.febit.libci.platform.console.model.auth.LoginForm;
import org.febit.libci.platform.console.model.auth.MfaLoginForm;
import org.febit.libci.platform.console.model.auth.PasswordChangeForm;
import org.febit.libci.platform.console.repository.AccountRepo;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.jmodel.po.AccountPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Spy
    private final AppAuth auth = AppAuthImpl.ofRunner(1L);
    @Spy
    private final UserLoginProps props = new UserLoginProps(3600, 300, "LibCI");

    @Mock
    private AccountRepo repo;
    @Mock
    private AccountAssembler accountAssembler;
    @Mock
    private AuthTokenCodec tokenCodec;
    @Mock
    private MfaChallengeCodec mfaChallengeCodec;
    @Mock
    private PasswordHashEncoder passwordEncoder;
    @Mock
    private AccountMfaService mfaService;
    @Mock
    private Audits audits;
    @Mock
    private AuthMetrics metrics;
    @Mock
    private ClientIpResolver clientIpResolver;

    @InjectMocks
    private AccountService service;

    @BeforeEach
    void setUp() {
        lenient().when(accountAssembler.vo(any(AccountPO.class)))
                .thenAnswer(inv -> AccountVO.of(inv.getArgument(0)));
    }

    private static AccountPO account(AccountKind kind, @Nullable String passwordHash) {
        var po = new AccountPO();
        po.setId(1L);
        po.setUsername("user");
        po.setDisplayName("User");
        po.setStatus(AccountStatus.ACTIVE);
        po.setKind(kind);
        po.setAvatarRevision(0);
        po.setPasswordHash(passwordHash);
        return po;
    }

    private static AppAuth userAuth() {
        return AppAuthImpl.of(account(AccountKind.USER, "hash"));
    }

    private AccountService serviceWith(AppAuth auth) {
        return new AccountService(auth, clientIpResolver, props, repo, accountAssembler, tokenCodec,
                mfaChallengeCodec, passwordEncoder, mfaService, audits, metrics);
    }

    private LoginForm loginForm(String username, String password) {
        var form = new LoginForm();
        form.setUsername(username);
        form.setPassword(SecretString.of(password));
        return form;
    }

    private PasswordChangeForm passwordChangeForm(String oldPassword, String newPassword) {
        var form = new PasswordChangeForm();
        form.setOldPassword(SecretString.of(oldPassword));
        form.setNewPassword(SecretString.of(newPassword));
        return form;
    }

    @Test
    void loginFailsWhenAccountMissing() {
        when(repo.findValidByUsername("ghost")).thenReturn(null);

        assertThatThrownBy(() -> service.login(loginForm("ghost", "p")))
                .hasMessageContaining("Invalid username or incorrect password");
        verify(audits, never()).publishAfterCommit(any());
        verify(metrics).loginFailed("not_found");
    }

    @Test
    void loginFailsWhenPasswordNotSet() {
        var acc = account(AccountKind.USER, null);
        when(repo.findValidByUsername("user")).thenReturn(acc);

        assertThatThrownBy(() -> service.login(loginForm("user", "p")))
                .hasMessageContaining("Invalid username or incorrect password");
    }

    @Test
    void loginFailsForBotAccount() {
        var acc = account(AccountKind.BOT, "hash");
        when(repo.findValidByUsername("bot")).thenReturn(acc);

        assertThatThrownBy(() -> service.login(loginForm("bot", "p")))
                .hasMessageContaining("Invalid username or incorrect password");
    }

    @Test
    void loginFailsForBadPassword() {
        var acc = account(AccountKind.USER, "hash");
        when(repo.findValidByUsername("user")).thenReturn(acc);
        when(passwordEncoder.matches(SecretString.of("p"), "hash")).thenReturn(false);

        assertThatThrownBy(() -> service.login(loginForm("user", "p")))
                .hasMessageContaining("Invalid username or incorrect password");
    }

    @Test
    void loginSucceedsAndIssuesToken() {
        var acc = account(AccountKind.USER, "hash");
        when(repo.findValidByUsername("user")).thenReturn(acc);
        when(passwordEncoder.matches(SecretString.of("p"), "hash")).thenReturn(true);
        when(tokenCodec.generate(any(), any())).thenReturn(SecretString.of("tok"));

        when(clientIpResolver.resolve()).thenReturn("203.0.113.7");
        var vo = service.login(loginForm("user", "p"));

        assertEquals("tok", vo.getToken().reveal());
        assertNotNull(vo.getExpireAt());
        assertNotNull(vo.getAccount());
        verify(repo).markLogin(eq(1L), eq("203.0.113.7"));
        verify(audits).publishAfterCommit(any());
    }

    @Test
    void loginWithoutRequestScopeStillRecordsTheLogin() {
        when(repo.findValidByUsername("user")).thenReturn(account(AccountKind.USER, "hash"));
        when(passwordEncoder.matches(SecretString.of("p"), "hash")).thenReturn(true);
        when(tokenCodec.generate(any(), any())).thenReturn(SecretString.of("tok"));

        service.login(loginForm("user", "p"));

        verify(repo).markLogin(eq(1L), isNull());
    }

    private static AccountPO mfaAccount() {
        var po = account(AccountKind.USER, "hash");
        po.setMfaEnabled(true);
        return po;
    }

    private static MfaLoginForm mfaLoginForm(String mfaToken, String code) {
        var form = new MfaLoginForm();
        form.setMfaToken(SecretString.of(mfaToken));
        form.setCode(SecretString.of(code));
        return form;
    }

    @Test
    void loginRequiresSecondFactorWhenEnabled() {
        var acc = mfaAccount();
        when(repo.findValidByUsername("user")).thenReturn(acc);
        when(passwordEncoder.matches(SecretString.of("p"), "hash")).thenReturn(true);
        when(mfaChallengeCodec.generate(any(), any())).thenReturn(SecretString.of("challenge"));

        var vo = service.login(loginForm("user", "p"));

        assertTrue(vo.isMfaRequired());
        assertEquals("challenge", vo.getMfaToken().reveal());
        assertNull(vo.getToken());
        assertEquals("user", vo.getAccount().getUsername());
        assertNull(vo.getExpireAt());
        verify(repo, never()).markLogin(eq(1L), any());
        verify(tokenCodec, never()).generate(any(), any());
        verify(audits, never()).publishAfterCommit(any());
    }

    @Test
    void loginMfaIssuesSessionForValidCode() {
        var acc = mfaAccount();
        when(mfaChallengeCodec.parse(SecretString.of("challenge"))).thenReturn(1L);
        when(repo.findValidById(1L)).thenReturn(acc);
        when(mfaService.verifyForLogin(acc, SecretString.of("123456"))).thenReturn(true);
        when(tokenCodec.generate(any(), any())).thenReturn(SecretString.of("tok"));

        when(clientIpResolver.resolve()).thenReturn("203.0.113.7");
        var vo = service.loginMfa(mfaLoginForm("challenge", "123456"));

        assertEquals("tok", vo.getToken().reveal());
        assertFalse(vo.isMfaRequired());
        assertNotNull(vo.getAccount());
        verify(mfaChallengeCodec).parse(SecretString.of("challenge"));
        verify(repo).markLogin(eq(1L), eq("203.0.113.7"));
        verify(audits).publishAfterCommit(any());
    }

    @Test
    void loginMfaRejectsWrongCode() {
        var acc = mfaAccount();
        when(mfaChallengeCodec.parse(SecretString.of("challenge"))).thenReturn(1L);
        when(repo.findValidById(1L)).thenReturn(acc);
        when(mfaService.verifyForLogin(acc, SecretString.of("000000"))).thenReturn(false);

        assertThatThrownBy(() -> service.loginMfa(mfaLoginForm("challenge", "000000")))
                .hasMessageContaining("Incorrect or expired verification code");

        verify(audits, never()).publishAfterCommit(any());
    }

    @Test
    void loginMfaRejectsBlockedAccount() {
        var acc = mfaAccount();
        acc.setStatus(AccountStatus.BLOCKED);
        when(mfaChallengeCodec.parse(SecretString.of("challenge"))).thenReturn(1L);
        when(repo.findValidById(1L)).thenReturn(acc);

        assertThatThrownBy(() -> service.loginMfa(mfaLoginForm("challenge", "123456")))
                .hasMessageContaining("not active for this account");
    }

    @Test
    void loginMfaRejectsUnreadableChallenge() {
        when(mfaChallengeCodec.parse(SecretString.of("stale"))).thenThrow(ConsoleErrors.CONSOLE_MFA_CHALLENGE_INVALID
                .exception("Second factor challenge expired or invalid"));

        assertThatThrownBy(() -> service.loginMfa(mfaLoginForm("stale", "123456")))
                .hasMessageContaining("challenge expired or invalid");
    }

    @Test
    void renewTokenIssuesFreshTokenForUserSession() {
        when(repo.require(1L)).thenReturn(account(AccountKind.USER, "hash"));
        when(tokenCodec.generate(any(), any())).thenReturn(SecretString.of("renewed"));
        var service = serviceWith(userAuth());

        var vo = service.renewToken();

        assertEquals("renewed", vo.getToken().reveal());
        assertTrue(vo.getExpireAt().isAfter(Instant.now().plusSeconds(3000)));

        verify(repo).touchLiveness(1L);
        var captor = ArgumentCaptor.forClass(SysAuditEvent.Builder.class);
        verify(audits).publishAfterCommit(captor.capture());
        assertEquals(SysAuditType.AUTH_TOKEN_RENEWED, captor.getValue().build().eventType());
    }

    @Test
    void renewTokenRejectsNonUserSession() {
        var service = serviceWith(AppAuthImpl.ofRunner(1L));

        assertThatThrownBy(service::renewToken)
                .hasMessageContaining("Only user sessions");
    }

    @Test
    void renewTokenRejectsBlockedAccount() {
        var acc = account(AccountKind.USER, "hash");
        acc.setStatus(AccountStatus.BLOCKED);
        when(repo.require(1L)).thenReturn(acc);
        var service = serviceWith(userAuth());

        assertThatThrownBy(service::renewToken)
                .hasMessageContaining("not active");
    }

    @Test
    void changePasswordForbidsBotAccount() {
        var acc = account(AccountKind.BOT, null);
        when(repo.require(1L)).thenReturn(acc);

        assertThatThrownBy(() -> service.changePassword(passwordChangeForm("old", "new")))
                .hasMessageContaining("not allowed to change password");
    }

    @Test
    void changePasswordRejectsWrongOldPassword() {
        var acc = account(AccountKind.USER, "hash");
        when(repo.require(1L)).thenReturn(acc);
        when(passwordEncoder.matches(SecretString.of("old"), "hash")).thenReturn(false);

        assertThatThrownBy(() -> service.changePassword(passwordChangeForm("old", "new")))
                .hasMessageContaining("Invalid username or incorrect password");
    }

    @Test
    void changePasswordSucceedsAndPersistsNewHash() {
        var acc = account(AccountKind.USER, "hash");
        when(repo.require(1L)).thenReturn(acc);
        when(passwordEncoder.matches(SecretString.of("old"), "hash")).thenReturn(true);
        when(passwordEncoder.encode(SecretString.of("new"))).thenReturn("newHash");

        service.changePassword(passwordChangeForm("old", "new"));

        verify(repo).changePasswordHash(1L, "newHash");
        verify(audits).publishAfterCommit(any());
    }

    @Test
    void resetPasswordForbidsBotAccount() {
        var acc = account(AccountKind.BOT, null);
        when(repo.require(2L)).thenReturn(acc);

        assertThatThrownBy(() -> service.resetPassword(2L, SecretString.of("x")))
                .hasMessageContaining("not allowed to have a password");
    }

    @Test
    void resetPasswordClearsHashWhenRawPasswordNull() {
        var acc = account(AccountKind.USER, "hash");
        when(repo.require(2L)).thenReturn(acc);

        service.resetPassword(2L, null);

        verify(repo).changePasswordHash(2L, null);
        verify(repo).touchLiveness(2L);
    }

    @Test
    void resetPasswordSetsEncodedHash() {
        var acc = account(AccountKind.USER, "hash");
        when(repo.require(2L)).thenReturn(acc);
        when(passwordEncoder.encode(SecretString.of("x"))).thenReturn("newHash");

        service.resetPassword(2L, SecretString.of("x"));

        verify(repo).changePasswordHash(2L, "newHash");
        verify(repo).touchLiveness(2L);
    }

    @Test
    void resetMfaForbidsBotAccount() {
        when(repo.require(2L)).thenReturn(account(AccountKind.BOT, null));

        assertThatThrownBy(() -> service.resetMfa(2L))
                .hasMessageContaining("not allowed to have second factor authentication");
        verify(repo, never()).disableMfa(any(), any());
    }

    @Test
    void resetMfaClearsSecondFactorAndPublishesAudit() {
        when(repo.require(2L)).thenReturn(mfaAccount());

        service.resetMfa(2L);

        verify(repo).disableMfa(2L, auth);
        verify(repo).touchLiveness(2L);
        var captor = ArgumentCaptor.forClass(SysAuditEvent.Builder.class);
        verify(audits).publishAfterCommit(captor.capture());
        assertEquals(SysAuditType.ACCOUNT_MFA_RESET, captor.getValue().build().eventType());
    }

    @Test
    void resetMfaIsIdempotentWhenMfaDisabled() {
        when(repo.require(2L)).thenReturn(account(AccountKind.USER, "hash"));

        service.resetMfa(2L);

        verify(repo).disableMfa(2L, auth);
        verify(audits).publishAfterCommit(any());
    }
}
