/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.common.jooq.SearchForm;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.auth.AccountAuthCache;
import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.common.domain.audit.SysAuditEvent;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.auth.PasswordHashEncoder;
import org.febit.libci.platform.console.model.account.AccountCreateForm;
import org.febit.libci.platform.console.model.account.AccountFilter;
import org.febit.libci.platform.console.model.account.AccountUpdateForm;
import org.febit.libci.platform.console.model.audit.data.AccountCreatedData;
import org.febit.libci.platform.console.model.audit.data.AccountDeletedData;
import org.febit.libci.platform.console.model.audit.data.AccountUpdatedData;
import org.febit.libci.platform.console.repository.dao.AccountDao;
import org.febit.libci.platform.console.repository.dao.AccountLivenessDao;
import org.febit.libci.platform.jmodel.po.AccountPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountRepoTest {

    private static final long ACCOUNT_ID = 7L;
    private static final String USERNAME = "alice";

    @Mock
    private AppAuth auth;
    @Mock
    private AccountDao dao;
    @Mock
    private AccountLivenessDao livenessDao;
    @Mock
    private Audits audits;
    @Mock
    private IssuedCredentialRegistry credentials;
    @Mock
    private AccountAuthCache authCache;
    @Mock
    private PasswordHashEncoder passwordEncoder;
    @Mock
    private StoredValueCipher cipher;

    @InjectMocks
    private AccountRepo repo;

    private static AccountPO account(long id, String username) {
        var po = new AccountPO();
        po.setId(id);
        po.setUsername(username);
        po.setDisplayName("Alice");
        po.setKind(AccountKind.USER);
        po.setStatus(AccountStatus.ACTIVE);
        po.setAvatarRevision(0);
        return po;
    }

    private static AccountCreateForm createForm(@Nullable AccountKind kind, @Nullable String password) {
        var form = new AccountCreateForm();
        form.setUsername(USERNAME);
        form.setDisplayName("Alice");
        form.setKind(kind);
        form.setPassword(SecretString.ofNullable(password));
        return form;
    }

    private SysAuditEvent capturedAudit() {
        var captor = ArgumentCaptor.forClass(SysAuditEvent.Builder.class);
        verify(audits).publish(captor.capture());
        return captor.getValue().build();
    }

    @Test
    void findValidByUsernamePassesTheNullableResultThrough() {
        when(dao.findValidByUsername(USERNAME)).thenReturn(null);

        assertNull(repo.findValidByUsername(USERNAME));
    }

    @Test
    void requireReturnsTheValidAccount() {
        var po = account(ACCOUNT_ID, USERNAME);
        when(dao.findValidById(ACCOUNT_ID)).thenReturn(po);

        assertThat(repo.require(ACCOUNT_ID)).isSameAs(po);
    }

    @Test
    void searchAndCountByPassThrough() {
        when(dao.page(any(Pagination.class), any(SearchForm.class)))
                .thenReturn(Page.of(1, 20, 1, List.of(account(ACCOUNT_ID, USERNAME))));
        when(dao.countBy(any(AccountFilter.class))).thenReturn(1L);

        var rows = repo.search(Pagination.of(1, 20), new AccountFilter()).getRows();
        assertThat(rows).hasSize(1);
        assertEquals(USERNAME, rows.getFirst().getUsername());
        assertEquals(1L, repo.countBy(new AccountFilter()));
        verifyNoInteractions(livenessDao);
    }

    @Test
    void touchLivenessDelegatesToTheDao() {
        repo.touchLiveness(ACCOUNT_ID);

        verify(livenessDao).touch(eq(ACCOUNT_ID), any(Instant.class));
    }

    @Test
    void markLoginDelegatesToTheDao() {
        repo.markLogin(ACCOUNT_ID, "203.0.113.7");

        verify(livenessDao).markLogin(eq(ACCOUNT_ID), any(Instant.class), eq("203.0.113.7"));
    }

    @Test
    void changePasswordHashWritesThroughWithoutTouchingTheRow() {
        repo.changePasswordHash(ACCOUNT_ID, "hash");

        verify(dao).updatePasswordHash(eq(ACCOUNT_ID), eq("hash"), any());
        verifyNoInteractions(audits);
    }

    @Test
    void deleteByIdsPublishesOneAuditPerDeletedAccount() {
        when(dao.findByIds(List.of(1L, 2L)))
                .thenReturn(List.of(account(1L, "a"), account(2L, "b")));

        repo.deleteByIds(List.of(1L, 2L));

        verify(dao).deleteByIds(eq(List.of(1L, 2L)), any());
        verify(livenessDao).deleteByAccounts(List.of(1L, 2L));
        verify(credentials, times(2)).revokeBySubject(
                eq(IssuedCredentialSubjectType.ACCOUNT), any());
        verify(audits, times(2)).publish(any());
    }

    @Test
    void create_hashesUserPassword() {
        when(passwordEncoder.encode(SecretString.of("secret"))).thenReturn("HASH");

        var po = repo.create(createForm(AccountKind.USER, "secret"));

        assertEquals(USERNAME, po.getUsername());
        var captor = ArgumentCaptor.forClass(AccountPO.class);
        verify(dao).insert(captor.capture());
        assertEquals("HASH", captor.getValue().getPasswordHash());
        assertEquals(AccountStatus.ACTIVE, captor.getValue().getStatus());
        assertEquals(0, captor.getValue().getAvatarRevision());
        verify(livenessDao).init(any(), any(Instant.class));
        var data = assertInstanceOf(AccountCreatedData.class, capturedAudit().data());
        assertEquals(USERNAME, data.username());
    }

    @Test
    void create_rejectsDuplicateUsername() {
        when(dao.existsByUsername(USERNAME)).thenReturn(true);

        var ex = assertThrows(RuntimeException.class, () -> repo.create(createForm(null, null)));

        assertThat(ex).hasMessageContaining("Username already exists");
        verify(dao, never()).insert(any(AccountPO.class));
        verifyNoInteractions(audits);
    }

    @Test
    void create_botHoldsNoPassword() {
        repo.create(createForm(AccountKind.BOT, "secret"));

        var captor = ArgumentCaptor.forClass(AccountPO.class);
        verify(dao).insert(captor.capture());
        assertEquals(AccountKind.BOT, captor.getValue().getKind());
        assertNull(captor.getValue().getPasswordHash());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void create_passwordlessUserIsAllowed() {
        repo.create(createForm(AccountKind.USER, ""));

        var captor = ArgumentCaptor.forClass(AccountPO.class);
        verify(dao).insert(captor.capture());
        assertNull(captor.getValue().getPasswordHash());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void create_defaultsKindToUser() {
        repo.create(createForm(null, null));

        var captor = ArgumentCaptor.forClass(AccountPO.class);
        verify(dao).insert(captor.capture());
        assertEquals(AccountKind.USER, captor.getValue().getKind());
    }

    @Test
    void create_rejectsInvalidUsername() {
        var form = new AccountCreateForm();
        form.setUsername("Bad Name");
        form.setDisplayName("Bad");

        assertThrows(RuntimeException.class, () -> repo.create(form));
        verify(dao, never()).insert(any(AccountPO.class));
    }

    @Test
    void create_rejectsReservedPrefixForRegularAccount() {
        var form = new AccountCreateForm();
        form.setUsername("bot_runner");
        form.setDisplayName("Bot Runner");

        assertThrows(RuntimeException.class, () -> repo.create(form));
        verify(dao, never()).insert(any(AccountPO.class));
    }

    @Test
    void create_allowsReservedPrefixForBotAccount() {
        var form = new AccountCreateForm();
        form.setUsername("bot_runner");
        form.setDisplayName("Bot Runner");
        form.setKind(AccountKind.BOT);

        repo.create(form);

        verify(dao).insert(any(AccountPO.class));
    }

    @Test
    void update_recordsDisplayNameChange() {
        when(dao.findValidById(ACCOUNT_ID)).thenReturn(account(ACCOUNT_ID, USERNAME));
        var form = new AccountUpdateForm();
        form.setDisplayName("Alice B");

        repo.update(ACCOUNT_ID, form);

        verify(dao).updateDisplayName(eq(ACCOUNT_ID), eq("Alice B"), any());
        var data = assertInstanceOf(AccountUpdatedData.class, capturedAudit().data());
        assertEquals(USERNAME, data.username());
        assertThat(data.changes()).containsExactly("displayName");
    }

    @Test
    void updateSelf_skipsWriteWhenDisplayNameAbsent() {
        when(dao.findValidById(ACCOUNT_ID)).thenReturn(account(ACCOUNT_ID, USERNAME));

        repo.updateSelf(ACCOUNT_ID, null);

        verify(dao, never()).updateDisplayName(anyLong(), any(), any());
    }

    @Test
    void updateSelf_writesWhenDisplayNamePresent() {
        when(dao.findValidById(ACCOUNT_ID)).thenReturn(account(ACCOUNT_ID, USERNAME));

        repo.updateSelf(ACCOUNT_ID, "Alice B");

        verify(dao).updateDisplayName(eq(ACCOUNT_ID), eq("Alice B"), any());
        verifyNoInteractions(audits);
    }

    @Test
    void enableAndBlock_toggleStatus() {
        when(dao.findValidById(ACCOUNT_ID)).thenReturn(account(ACCOUNT_ID, USERNAME));

        repo.enable(ACCOUNT_ID);
        repo.block(ACCOUNT_ID);

        verify(dao).updateStatus(eq(ACCOUNT_ID), eq(AccountStatus.ACTIVE), any());
        verify(dao).updateStatus(eq(ACCOUNT_ID), eq(AccountStatus.BLOCKED), any());
        verify(authCache, times(2)).evict(ACCOUNT_ID);
        verify(credentials).revokeBySubject(IssuedCredentialSubjectType.ACCOUNT, String.valueOf(ACCOUNT_ID));
    }

    @Test
    void deleteById_publishesDeletion() {
        when(dao.findValidById(ACCOUNT_ID)).thenReturn(account(ACCOUNT_ID, USERNAME));

        repo.deleteById(ACCOUNT_ID);

        verify(dao).deleteById(eq(ACCOUNT_ID), any());
        verify(livenessDao).deleteByAccount(ACCOUNT_ID);
        var data = assertInstanceOf(AccountDeletedData.class, capturedAudit().data());
        assertEquals(USERNAME, data.username());
    }

    @Test
    void require_reportsMissingAccount() {
        when(dao.findValidById(ACCOUNT_ID)).thenReturn(null);

        var ex = assertThrows(RuntimeException.class, () -> repo.require(ACCOUNT_ID));

        assertThat(ex).hasMessageContaining("Account not found");
    }

    @Test
    void briefsByIds_shortCircuitsEmptyInput() {
        assertThat(repo.briefsByIds(List.of())).isEmpty();
        assertThat(repo.briefsByIds(null)).isEmpty();
        verifyNoInteractions(dao);
    }

    @Test
    void meUsesTheCurrentSubject() {
        var po = account(ACCOUNT_ID, USERNAME);
        when(auth.sid()).thenReturn(ACCOUNT_ID);
        when(dao.findValidById(ACCOUNT_ID)).thenReturn(po);

        assertThat(repo.me()).isSameAs(po);
    }

    @Test
    void updateMfaSecretEncryptsInsideTheRepo() throws CryptoException {
        var payload = new CipherPayload(
                new CryptoKeyRef("account-mfa", "v1"), new CipherBlob("iv", "ct"));
        when(cipher.encryptUtf8("secret", "account-mfa")).thenReturn(payload);
        when(dao.updateMfaSecret(ACCOUNT_ID, payload, auth)).thenReturn(1);

        repo.updateMfaSecret(ACCOUNT_ID, SecretString.of("secret"), auth);

        verify(dao).updateMfaSecret(ACCOUNT_ID, payload, auth);
    }

    @Test
    void revealMfaSecretDecryptsInsideTheRepo() throws CryptoException {
        var payload = new CipherPayload(
                new CryptoKeyRef("account-mfa", "v1"), new CipherBlob("iv", "ct"));
        var po = account(ACCOUNT_ID, USERNAME);
        po.setMfaSecret(payload);
        when(cipher.decryptUtf8(payload, payload.blob())).thenReturn("secret");

        assertThat(repo.revealMfaSecret(po).reveal()).isEqualTo("secret");
        assertNull(repo.revealMfaSecret(account(ACCOUNT_ID, USERNAME)));
    }

    @Test
    void deactivateEvictsAuthContextAfterRevokingCredentials() {
        var po = account(ACCOUNT_ID, USERNAME);
        when(dao.findValidById(ACCOUNT_ID)).thenReturn(po);

        repo.deactivate(ACCOUNT_ID);

        var order = inOrder(credentials, authCache);
        order.verify(credentials).revokeBySubject(IssuedCredentialSubjectType.ACCOUNT, String.valueOf(ACCOUNT_ID));
        order.verify(authCache).evict(ACCOUNT_ID);
        verify(dao).updateStatus(ACCOUNT_ID, AccountStatus.DEACTIVATED, auth);
    }
}
