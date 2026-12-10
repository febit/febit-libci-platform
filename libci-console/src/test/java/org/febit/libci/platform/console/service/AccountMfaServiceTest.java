/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.common.domain.audit.SysAuditEvent;
import org.febit.libci.platform.common.domain.audit.SysAuditType;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.util.TotpUtils;
import org.febit.libci.platform.console.config.UserLoginProps;
import org.febit.libci.platform.console.model.account.MfaCodeForm;
import org.febit.libci.platform.console.repository.AccountRepo;
import org.febit.libci.platform.jmodel.po.AccountPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountMfaServiceTest {

    private static final String SECRET = "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP";
    private static final CryptoKeyRef KEY = new CryptoKeyRef("account-mfa", "v1");
    private static final CipherPayload PAYLOAD = new CipherPayload(KEY, new CipherBlob("iv", "ct"));

    @Spy
    private final AppAuth auth = AppAuthImpl.of(account(AccountKind.USER, false, null));

    @Mock
    private AccountRepo repo;
    @Mock
    private UserLoginProps props;
    @Mock
    private Audits audits;

    @InjectMocks
    private AccountMfaService service;

    private static AccountPO account(AccountKind kind, boolean enabled, @Nullable String secret) {
        var po = new AccountPO();
        po.setId(1L);
        po.setUsername("user");
        po.setDisplayName("User");
        po.setStatus(AccountStatus.ACTIVE);
        po.setKind(kind);
        po.setMfaEnabled(enabled);
        if (secret != null) {
            po.setMfaSecret(PAYLOAD);
        }
        return po;
    }

    private static MfaCodeForm codeForm(String code) {
        var form = new MfaCodeForm();
        form.setCode(SecretString.of(code));
        return form;
    }

    @Test
    void enrollStoresSecretAndReturnsOnboardingUri() {
        when(repo.findValidById(1L)).thenReturn(account(AccountKind.USER, false, null));
        when(props.mfaIssuer()).thenReturn("LibCI");

        var vo = service.enroll();

        var secret = vo.secret().reveal();
        assertThat(secret).matches("[A-Z2-7]{32}");
        assertThat(vo.otpauthUri())
                .contains("otpauth://totp/")
                .contains("secret=" + secret)
                .contains("issuer=LibCI");
        var secretCaptor = ArgumentCaptor.forClass(SecretString.class);
        verify(repo).updateMfaSecret(eq(1L), secretCaptor.capture(), any());
        assertThat(secretCaptor.getValue().reveal()).isEqualTo(secret);
        verify(repo, never()).enableMfa(any(), any(), any());
    }

    @Test
    void enrollRejectsBotAccount() {
        when(repo.findValidById(1L)).thenReturn(account(AccountKind.BOT, false, null));

        assertThatThrownBy(service::enroll)
                .hasMessageContaining("Only user accounts");

        verify(repo, never()).updateMfaSecret(any(), any(), any());
    }

    @Test
    void enrollRejectsAlreadyEnabledAccount() {
        when(repo.findValidById(1L)).thenReturn(account(AccountKind.USER, true, SECRET));

        assertThatThrownBy(service::enroll)
                .hasMessageContaining("already enabled");
    }

    @Test
    void enableRejectsWrongCode() {
        when(repo.findValidById(1L)).thenReturn(account(AccountKind.USER, false, SECRET));
        when(repo.revealMfaSecret(any())).thenReturn(SecretString.of(SECRET));
        var staleCode = TotpUtils.generateCode(SecretString.of(SECRET), Instant.now().minusSeconds(300));

        assertThatThrownBy(() -> service.enable(codeForm(staleCode)))
                .hasMessageContaining("Incorrect or expired verification code");

        verify(repo, never()).enableMfa(any(), any(), any());
        verifyNoInteractions(audits);
    }

    @Test
    void enableRequiresAnEnrolledSecret() {
        when(repo.findValidById(1L)).thenReturn(account(AccountKind.USER, false, null));

        assertThatThrownBy(() -> service.enable(codeForm("123456")))
                .hasMessageContaining("not enrolled");
    }

    @Test
    void enableTurnsSecondFactorOnAndAudits() {
        when(repo.findValidById(1L)).thenReturn(account(AccountKind.USER, false, SECRET));
        when(repo.revealMfaSecret(any())).thenReturn(SecretString.of(SECRET));
        var code = TotpUtils.generateCode(SecretString.of(SECRET), Instant.now());

        service.enable(codeForm(code));

        verify(repo).enableMfa(eq(1L), any(Instant.class), any());
        var captor = ArgumentCaptor.forClass(SysAuditEvent.Builder.class);
        verify(audits).publishAfterCommit(captor.capture());
        assertThat(captor.getValue().build().eventType()).isEqualTo(SysAuditType.AUTH_MFA_ENABLED);
    }

    @Test
    void disableClearsSecretAndAudits() {
        when(repo.findValidById(1L)).thenReturn(account(AccountKind.USER, true, SECRET));
        when(repo.revealMfaSecret(any())).thenReturn(SecretString.of(SECRET));
        var code = TotpUtils.generateCode(SecretString.of(SECRET), Instant.now());

        service.disable(codeForm(code));

        verify(repo).disableMfa(eq(1L), any());
        var captor = ArgumentCaptor.forClass(SysAuditEvent.Builder.class);
        verify(audits).publishAfterCommit(captor.capture());
        assertThat(captor.getValue().build().eventType()).isEqualTo(SysAuditType.AUTH_MFA_DISABLED);
    }

    @Test
    void disableRejectsWrongCode() {
        when(repo.findValidById(1L)).thenReturn(account(AccountKind.USER, true, SECRET));
        when(repo.revealMfaSecret(any())).thenReturn(SecretString.of(SECRET));
        var staleCode = TotpUtils.generateCode(SecretString.of(SECRET), Instant.now().minusSeconds(300));

        assertThatThrownBy(() -> service.disable(codeForm(staleCode)))
                .hasMessageContaining("Incorrect or expired verification code");

        verify(repo, never()).disableMfa(any(), any());
    }

    @Test
    void disableRequiresSecondFactorEnrolled() {
        when(repo.findValidById(1L)).thenReturn(account(AccountKind.USER, false, null));

        assertThatThrownBy(() -> service.disable(codeForm("123456")))
                .hasMessageContaining("not enabled");
    }

    @Test
    void verifyForLoginFailsClosedWithoutSecret() {
        assertFalse(service.verifyForLogin(account(AccountKind.USER, true, null), SecretString.of("123456")));
    }

    @Test
    void verifyForLoginAcceptsValidCode() {
        when(repo.revealMfaSecret(any())).thenReturn(SecretString.of(SECRET));
        var code = TotpUtils.generateCode(SecretString.of(SECRET), Instant.now());

        assertTrue(service.verifyForLogin(account(AccountKind.USER, true, SECRET), SecretString.of(code)));
    }
}
