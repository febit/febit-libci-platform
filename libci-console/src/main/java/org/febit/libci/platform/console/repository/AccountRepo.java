/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.boot.auth.AuthSubject;
import org.febit.boot.util.Errors;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.auth.AccountAuthCache;
import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.util.Transactionals;
import org.febit.libci.platform.console.auth.PasswordHashEncoder;
import org.febit.libci.platform.console.model.account.*;
import org.febit.libci.platform.console.model.audit.data.AccountCreatedData;
import org.febit.libci.platform.console.model.audit.data.AccountDeletedData;
import org.febit.libci.platform.console.model.audit.data.AccountDisabledData;
import org.febit.libci.platform.console.model.audit.data.AccountEnabledData;
import org.febit.libci.platform.console.model.audit.data.AccountUpdatedData;
import org.febit.libci.platform.console.repository.dao.AccountDao;
import org.febit.libci.platform.console.repository.dao.AccountLivenessDao;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.jmodel.po.AccountPO;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;

import static org.febit.lang.util.Defaults.nvl;

@Repository
@RequiredArgsConstructor
public class AccountRepo {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9._-]*$");

    /**
     * Prefixes the platform assigns to its own automation accounts; a regular account must not take one.
     */
    private static final List<String> RESERVED_PREFIXES = List.of("bot_", "libci_", "sys_");

    private static final String FIELD_DISPLAY_NAME = "displayName";
    private static final String CIPHER_KEY_ID = "account-mfa";

    private final AppAuth auth;

    private final AccountDao dao;

    private final AccountLivenessDao livenessDao;

    private final Audits audits;
    private final IssuedCredentialRegistry credentials;
    private final AccountAuthCache authCache;

    private final PasswordHashEncoder passwordEncoder;

    private final StoredValueCipher cipher;

    public AccountPO require(Long id) {
        var entity = dao.findValidById(id);
        Errors.NOT_FOUND.whenNull(entity, "Account not found: {0}", id);
        assert entity != null;
        return entity;
    }

    @Nullable
    public AccountPO findValidByUsername(String username) {
        return dao.findValidByUsername(username);
    }

    @Nullable
    public AccountPO findValidById(Long id) {
        return dao.findValidById(id);
    }

    public AccountPO me() {
        return require(auth.sid());
    }

    public List<AccountPO> briefsByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return dao.findByIds(ids);
    }

    public Page<AccountPO> search(Pagination page, AccountFilter form) {
        return dao.page(page, form);
    }

    public Page<AccountPO> search(Pagination page, AccountAdminFilter form) {
        return dao.page(page, form);
    }

    public long countBy(AccountFilter form) {
        return dao.countBy(form);
    }

    /** Bumps the account's liveness timestamp; used by auth flows that prove the account is active. */
    @Transactional(rollbackFor = Exception.class)
    public void touchLiveness(Long accountId) {
        livenessDao.touch(accountId, Instant.now());
    }

    @Transactional(rollbackFor = Exception.class)
    public void markLogin(Long accountId, @Nullable String sourceIp) {
        livenessDao.markLogin(accountId, Instant.now(), sourceIp);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateMfaSecret(Long id, SecretString secret, AuthSubject subject) {
        var affected = dao.updateMfaSecret(id, encryptMfaSecret(secret), subject);
        Errors.NOT_FOUND.whenFalse(affected > 0, "Account not found: {0}", id);
    }

    @Nullable
    public SecretString revealMfaSecret(AccountPO account) {
        var payload = account.getMfaSecret();
        if (payload == null) {
            return null;
        }
        try {
            return SecretString.ofNullable(cipher.decryptUtf8(payload, payload.blob()));
        } catch (CryptoException e) {
            throw Errors.SYSTEM.exception("Failed to decrypt second factor secret: {0}", e.getMessage(), e);
        }
    }

    private CipherPayload encryptMfaSecret(SecretString secret) {
        try {
            return cipher.encryptUtf8(secret.reveal(), CIPHER_KEY_ID);
        } catch (CryptoException e) {
            throw Errors.SYSTEM.exception("Failed to encrypt second factor secret: {0}", e.getMessage(), e);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void enableMfa(Long id, Instant enrolledAt, AuthSubject subject) {
        var affected = dao.enableMfa(id, enrolledAt, subject);
        Errors.NOT_FOUND.whenFalse(affected > 0, "Account not found: {0}", id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void disableMfa(Long id, AuthSubject subject) {
        var affected = dao.disableMfa(id, subject);
        Errors.NOT_FOUND.whenFalse(affected > 0, "Account not found: {0}", id);
    }

    @Transactional(rollbackFor = Exception.class)
    public AccountPO create(AccountCreateForm form) {
        var username = form.getUsername();
        var password = form.getPassword();
        var kind = nvl(form.getKind(), AccountKind.USER);
        validateUsername(username, kind);
        ConsoleErrors.CONSOLE_NAME_CONFLICT.whenFalse(
                !dao.existsByUsername(username),
                "Username already exists: {0}", username
        );

        var po = new AccountPO();
        po.setUsername(username);
        po.setDisplayName(form.getDisplayName());
        po.setStatus(nvl(form.getStatus(), AccountStatus.ACTIVE));
        po.setAvatarRevision(0);
        po.setKind(kind);

        if (kind == AccountKind.BOT) {
            po.setPasswordHash(null);
        } else if (password != null && !password.isEmpty()) {
            po.setPasswordHash(passwordEncoder.encode(password));
        } else {
            po.setPasswordHash(null);
        }

        po.created(auth);
        dao.insert(po);
        livenessDao.init(po.getId(), Instant.now());
        audits.publish(AccountCreatedData.builder()
                .username(po.getUsername())
                .kind(po.getKind())
                .toEvent(ObjectRef.of(po))
        );
        return po;
    }

    private static void validateUsername(String username, AccountKind kind) {
        Errors.BAD_REQUEST.whenFalse(
                USERNAME_PATTERN.matcher(username).matches(),
                "Invalid username: {0}", username
        );
        if (kind == AccountKind.BOT) {
            return;
        }
        for (var prefix : RESERVED_PREFIXES) {
            Errors.BAD_REQUEST.whenFalse(
                    !username.startsWith(prefix),
                    "Username prefix is reserved: {0}", prefix
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, AccountUpdateForm form) {
        var entity = require(id);
        dao.updateDisplayName(id, form.getDisplayName(), auth);
        audits.publish(AccountUpdatedData.builder()
                .username(entity.getUsername())
                .changes(List.of(FIELD_DISPLAY_NAME))
                .toEvent(ObjectRef.of(entity))
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void enable(Long id) {
        var po = require(id);
        dao.updateStatus(id, AccountStatus.ACTIVE, auth);
        Transactionals.afterCommit(() -> authCache.evict(id));
        audits.publish(AccountEnabledData.builder()
                .username(po.getUsername())
                .toEvent(ObjectRef.of(po))
        );
    }

    /** Temporarily suspends an account (reversible). */
    @Transactional(rollbackFor = Exception.class)
    public void block(Long id) {
        suspend(id, AccountStatus.BLOCKED);
    }

    /** Voluntarily deactivates an account (reversible, keeps data and username reservation). */
    @Transactional(rollbackFor = Exception.class)
    public void deactivate(Long id) {
        suspend(id, AccountStatus.DEACTIVATED);
    }

    private void suspend(Long id, AccountStatus status) {
        var po = require(id);
        dao.updateStatus(id, status, auth);
        credentials.revokeBySubject(IssuedCredentialSubjectType.ACCOUNT, String.valueOf(id));
        Transactionals.afterCommit(() -> authCache.evict(id));
        audits.publish(AccountDisabledData.builder()
                .username(po.getUsername())
                .toEvent(ObjectRef.of(po))
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateSelf(Long id, @Nullable String displayName) {
        require(id);
        if (displayName == null) {
            return;
        }
        dao.updateDisplayName(id, displayName, auth);
    }

    @Transactional(rollbackFor = Exception.class)
    public void changePasswordHash(Long id, String passwordHash) {
        dao.updatePasswordHash(id, passwordHash, auth);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Long id) {
        var po = require(id);
        dao.deleteById(id, auth);
        livenessDao.deleteByAccount(id);
        credentials.revokeBySubject(IssuedCredentialSubjectType.ACCOUNT, String.valueOf(id));
        Transactionals.afterCommit(() -> authCache.evict(id));
        audits.publish(AccountDeletedData.builder()
                .username(po.getUsername())
                .toEvent(ObjectRef.of(po))
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        var accounts = dao.findByIds(ids);
        dao.deleteByIds(ids, auth);
        livenessDao.deleteByAccounts(ids);
        ids.forEach(id -> {
            credentials.revokeBySubject(IssuedCredentialSubjectType.ACCOUNT, String.valueOf(id));
            Transactionals.afterCommit(() -> authCache.evict(id));
        });
        for (var po : accounts) {
            audits.publish(AccountDeletedData.builder()
                    .username(po.getUsername())
                    .toEvent(ObjectRef.of(po))
            );
        }
    }
}
