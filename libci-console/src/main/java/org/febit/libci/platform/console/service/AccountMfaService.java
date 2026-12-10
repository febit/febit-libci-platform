/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.util.TotpUtils;
import org.febit.libci.platform.console.config.UserLoginProps;
import org.febit.libci.platform.console.model.account.MfaCodeForm;
import org.febit.libci.platform.console.model.account.MfaEnrollVO;
import org.febit.libci.platform.console.model.audit.data.MfaDisabledData;
import org.febit.libci.platform.console.model.audit.data.MfaEnabledData;
import org.febit.libci.platform.console.repository.AccountRepo;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.jmodel.po.AccountPO;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountMfaService {

    private final AppAuth auth;

    private final AccountRepo repo;

    private final UserLoginProps props;

    private final Audits audits;

    public MfaEnrollVO enroll() {
        var account = requireSelfAccount();
        requireNotEnabled(account);
        var secret = TotpUtils.newSecret();
        repo.updateMfaSecret(account.getId(), secret, auth);
        log.info("[Auth] Second factor enrollment started accountId={}", account.getId());
        return new MfaEnrollVO(
                secret,
                TotpUtils.otpauthUri(props.mfaIssuer(), account.getUsername(), secret)
        );
    }

    public void enable(MfaCodeForm form) {
        var account = requireSelfAccount();
        requireNotEnabled(account);
        var enrolledAt = Instant.now();
        verifyCode(account, form.getCode());
        repo.enableMfa(account.getId(), enrolledAt, auth);
        log.info("[Auth] Second factor enabled accountId={}", account.getId());
        audits.publishAfterCommit(MfaEnabledData.builder()
                .username(account.getUsername())
                .toEvent(ObjectRef.of(account))
        );
    }

    public void disable(MfaCodeForm form) {
        var account = requireSelfAccount();
        requireEnabled(account);
        verifyCode(account, form.getCode());
        repo.disableMfa(account.getId(), auth);
        log.info("[Auth] Second factor disabled accountId={}", account.getId());
        audits.publishAfterCommit(MfaDisabledData.builder()
                .username(account.getUsername())
                .toEvent(ObjectRef.of(account))
        );
    }

    /**
     * A missing or unreadable secret fails closed, never open.
     */
    public boolean verifyForLogin(AccountPO account, SecretString code) {
        var secret = repo.revealMfaSecret(account);
        if (secret == null) {
            log.warn("[Auth] Second factor enabled without a secret accountId={}", account.getId());
            return false;
        }
        return TotpUtils.verify(secret, code, Instant.now());
    }

    private AccountPO requireSelfAccount() {
        var account = repo.findValidById(auth.sid());
        Errors.NOT_FOUND.whenNull(account, "Account not found: {0}", auth.sid());
        assert account != null;
        if (AccountKind.USER != account.getKind()) {
            throw ConsoleErrors.CONSOLE_ACCESS_DENIED
                    .exception("Only user accounts can use second factor authentication");
        }
        return account;
    }

    private static void requireNotEnabled(AccountPO account) {
        if (Boolean.TRUE.equals(account.getMfaEnabled())) {
            throw ConsoleErrors.CONSOLE_MFA_ALREADY_ENABLED
                    .exception("Second factor authentication is already enabled");
        }
    }

    private static void requireEnabled(AccountPO account) {
        if (!Boolean.TRUE.equals(account.getMfaEnabled())) {
            throw ConsoleErrors.CONSOLE_MFA_NOT_ENROLLED
                    .exception("Second factor authentication is not enabled");
        }
    }

    private void verifyCode(AccountPO account, SecretString code) {
        var secret = repo.revealMfaSecret(account);
        if (secret == null) {
            throw ConsoleErrors.CONSOLE_MFA_NOT_ENROLLED
                    .exception("Second factor authentication is not enrolled");
        }
        if (!TotpUtils.verify(secret, code, Instant.now())) {
            throw ConsoleErrors.CONSOLE_MFA_CODE_INVALID
                    .exception("Incorrect or expired verification code");
        }
    }

}
