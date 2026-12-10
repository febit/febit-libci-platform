/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.boot.util.AuthErrors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.operation.Actors;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.web.ClientIpResolver;
import org.febit.libci.platform.console.assembler.AccountAssembler;
import org.febit.libci.platform.console.auth.AuthMetrics;
import org.febit.libci.platform.console.auth.PasswordHashEncoder;
import org.febit.libci.platform.console.auth.codec.MfaChallengeCodec;
import org.febit.libci.platform.console.config.UserLoginProps;
import org.febit.libci.platform.console.model.audit.data.AccountMfaResetData;
import org.febit.libci.platform.console.model.audit.data.AuthTokenRenewedData;
import org.febit.libci.platform.console.model.audit.data.LoginSucceededData;
import org.febit.libci.platform.console.model.audit.data.PasswordChangedData;
import org.febit.libci.platform.console.model.audit.data.PasswordResetData;
import org.febit.libci.platform.console.model.auth.AuthTokenVO;
import org.febit.libci.platform.console.model.auth.LoginForm;
import org.febit.libci.platform.console.model.auth.LoginVO;
import org.febit.libci.platform.console.model.auth.MfaLoginForm;
import org.febit.libci.platform.console.model.auth.PasswordChangeForm;
import org.febit.libci.platform.console.repository.AccountRepo;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.jmodel.po.AccountPO;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountService {

    private final AppAuth auth;

    private final ClientIpResolver clientIpResolver;

    private final UserLoginProps props;

    private final AccountRepo repo;
    private final AccountAssembler accountAssembler;

    private final AuthTokenCodec tokenCodec;
    private final MfaChallengeCodec mfaChallengeCodec;

    private final PasswordHashEncoder passwordEncoder;

    private final AccountMfaService mfaService;

    private final Audits audits;
    private final AuthMetrics metrics;

    public LoginVO login(LoginForm form) {
        var account = repo.findValidByUsername(form.getUsername());
        if (account == null || account.getPasswordHash() == null) {
            var reason = account == null ? "not_found" : "password_not_set";
            log.warn("[Auth] Login failed username={} reason={}", form.getUsername(), reason);
            metrics.loginFailed(reason);
            throw AuthErrors.UNAUTHORIZED
                    .exception("Invalid username or incorrect password");
        }
        if (AccountKind.BOT == account.getKind()) {
            log.warn("[Auth] Login failed username={} reason=bot_login_forbidden", form.getUsername());
            metrics.loginFailed("bot_login_forbidden");
            throw AuthErrors.UNAUTHORIZED
                    .exception("Invalid username or incorrect password");
        }

        if (!verifyPassword(form.getPassword(), account.getPasswordHash())) {
            log.warn("[Auth] Login failed username={} reason=bad_password", form.getUsername());
            metrics.loginFailed("bad_password");
            throw AuthErrors.UNAUTHORIZED
                    .exception("Invalid username or incorrect password");
        }

        if (Boolean.TRUE.equals(account.getMfaEnabled())) {
            var expireAt = Instant.now().plusSeconds(props.mfaChallengeExpireSeconds());
            log.info("[Auth] Second factor required accountId={}", account.getId());
            return LoginVO.builder()
                    .mfaRequired(true)
                    .mfaToken(mfaChallengeCodec.generate(account.getId(), expireAt))
                    .account(accountAssembler.vo(account))
                    .build();
        }

        return issueSession(account);
    }

    public LoginVO loginMfa(MfaLoginForm form) {
        var accountId = mfaChallengeCodec.parse(form.getMfaToken());
        var account = repo.findValidById(accountId);
        if (account == null
                || !account.getStatus().canAuthenticate()
                || !Boolean.TRUE.equals(account.getMfaEnabled())) {
            log.warn("[Auth] Second factor rejected accountId={} reason=not_allowed", accountId);
            throw ConsoleErrors.CONSOLE_MFA_CHALLENGE_INVALID
                    .exception("Second factor is not active for this account");
        }
        if (!mfaService.verifyForLogin(account, form.getCode())) {
            log.warn("[Auth] Second factor rejected accountId={} reason=bad_code", accountId);
            metrics.loginFailed("mfa_invalid");
            throw ConsoleErrors.CONSOLE_MFA_CODE_INVALID
                    .exception("Incorrect or expired verification code");
        }
        return issueSession(account);
    }

    private LoginVO issueSession(AccountPO account) {
        var issued = issueToken(account);
        repo.markLogin(account.getId(), clientIpResolver.resolve());
        log.info(
                "[Auth] Login success accountId={} username={} kind={}",
                account.getId(), account.getUsername(), account.getKind()
        );
        audits.publishAfterCommit(LoginSucceededData.builder()
                .username(account.getUsername())
                .toEvent(ObjectRef.of(account))
                .actor(Actors.of(AppAuthImpl.of(account)))
        );
        return LoginVO.builder()
                .token(issued.token())
                .expireAt(issued.expireAt())
                .account(accountAssembler.vo(account))
                .build();
    }

    public AuthTokenVO renewToken() {
        if (!auth.kind().isUser()) {
            throw AuthErrors.FORBIDDEN
                    .exception("Only user sessions are allowed to renew tokens");
        }
        var account = repo.require(auth.sid());
        // A blocked/deactivated account must not renew, or an old token could be renewed forever and the status change would be moot.
        if (!account.getStatus().canAuthenticate()) {
            log.warn("[Auth] Token renew rejected, account not active accountId={} status={}", account.getId(), account.getStatus());
            throw AuthErrors.UNAUTHORIZED
                    .exception("Account is not active");
        }
        var issued = issueToken(account);
        repo.touchLiveness(account.getId());
        log.info("[Auth] Token renewed accountId={}", account.getId());
        audits.publishAfterCommit(AuthTokenRenewedData.builder()
                .username(account.getUsername())
                .toEvent(ObjectRef.of(account))
        );
        return AuthTokenVO.builder()
                .token(issued.token())
                .expireAt(issued.expireAt())
                .build();
    }

    private IssuedToken issueToken(AccountPO account) {
        var expireAt = Instant.now().plusSeconds(props.tokenExpireSeconds());
        return new IssuedToken(tokenCodec.generate(AppAuthImpl.of(account), expireAt), expireAt);
    }

    private record IssuedToken(SecretString token, Instant expireAt) {
    }

    public boolean verifyPassword(SecretString password, @Nullable String passwordHash) {
        var match = passwordEncoder.matches(password, passwordHash);

        if (!match && log.isDebugEnabled()) {
            log.debug("[Auth] Unauthorized: incorrect password");
        }
        return match;
    }

    public void changePassword(PasswordChangeForm form) {
        var account = repo.require(auth.sid());
        if (AccountKind.BOT == account.getKind()) {
            throw AuthErrors.FORBIDDEN
                    .exception("Bot account is not allowed to change password");
        }
        if (!verifyPassword(form.getOldPassword(), account.getPasswordHash())) {
            throw AuthErrors.UNAUTHORIZED
                    .exception("Invalid username or incorrect password");
        }

        var newHash = passwordEncoder.encode(form.getNewPassword());

        repo.changePasswordHash(auth.sid(), newHash);
        log.info("[Auth] Password changed accountId={}", auth.sid());
        audits.publishAfterCommit(PasswordChangedData.builder()
                .username(account.getUsername())
                .toEvent(ObjectRef.of(account))
        );
    }

    public void resetPassword(Long accountId, @Nullable SecretString rawPassword) {
        var account = repo.require(accountId);
        if (AccountKind.BOT == account.getKind()) {
            throw AuthErrors.FORBIDDEN
                    .exception("Bot account is not allowed to have a password");
        }
        if (rawPassword == null || rawPassword.isEmpty()) {
            repo.changePasswordHash(accountId, null);
            log.info("[Auth] Password reset (cleared) accountId={} by={}", accountId, auth.sid());
        } else {
            repo.changePasswordHash(accountId, passwordEncoder.encode(rawPassword));
            log.info("[Auth] Password reset accountId={} by={}", accountId, auth.sid());
        }
        audits.publishAfterCommit(PasswordResetData.builder()
                .username(account.getUsername())
                .toEvent(ObjectRef.of(account))
        );
        repo.touchLiveness(accountId);
    }

    public void resetMfa(Long accountId) {
        var account = repo.require(accountId);
        if (AccountKind.BOT == account.getKind()) {
            throw AuthErrors.FORBIDDEN
                    .exception("Bot account is not allowed to have second factor authentication");
        }
        repo.disableMfa(accountId, auth);
        log.info("[Auth] MFA reset accountId={} by={}", accountId, auth.sid());
        audits.publishAfterCommit(AccountMfaResetData.builder()
                .username(account.getUsername())
                .toEvent(ObjectRef.of(account))
        );
        repo.touchLiveness(accountId);
    }

}
