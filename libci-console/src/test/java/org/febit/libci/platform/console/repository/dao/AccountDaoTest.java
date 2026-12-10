/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.common.domain.avatar.AvatarImageFormat;
import org.febit.libci.platform.common.domain.avatar.AvatarMeta;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.jmodel.po.AccountPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Three visibility tiers; do not mix them up: {@code findValidByUsername} needs enabled + alive, {@code findValidById}
 * only alive, {@code findByIds}/{@code findDisplayNameById} not even alive.
 */
@RealPostgresTest
class AccountDaoTest {

    private static final CryptoKeyRef KEY_REF = new CryptoKeyRef("account-mfa", "v1");

    private static AvatarMeta avatar(int size) {
        return AvatarMeta.uploaded(AvatarImageFormat.PNG, size, size);
    }

    private static AccountPO seedAlive(AccountDao dao, String username, boolean enabled, String displayName) {
        return SeedData.insertOne(dao, """
                {"username": "%s", "displayName": "%s", "status": "%s", "passwordHash": "hash-1"}
                """.formatted(username, displayName, enabled ? "ACTIVE" : "BLOCKED"));
    }

    private static AccountPO seedDeleted(AccountDao dao, String username, String displayName) {
        return SeedData.insertOne(dao, """
                {"username": "%s", "displayName": "%s", "deletedAt": "2026-01-01T00:00:00Z"}
                """.formatted(username, displayName));
    }

    @Test
    void findValidByUsernameRequiresEnabledAndAlive(AccountDao dao) {
        var ok = seedAlive(dao, "alice", true, "Alice");
        seedAlive(dao, "bob", false, "Bob");
        seedDeleted(dao, "carol", "Carol");

        assertEquals(ok.getId(), dao.findValidByUsername("alice").getId());
        assertNull(dao.findValidByUsername("bob"));
        assertNull(dao.findValidByUsername("carol"));
        assertNull(dao.findValidByUsername("nobody"));
    }

    @Test
    void findValidByIdIgnoresEnabled(AccountDao dao) {
        var disabled = seedAlive(dao, "bob", false, "Bob");
        var deleted = seedDeleted(dao, "carol", "Carol");

        assertEquals(disabled.getId(), dao.findValidById(disabled.getId()).getId());
        assertNull(dao.findValidById(deleted.getId()));
        assertNull(dao.findValidById(999L));
    }

    @Test
    void findByIdsReturnsSoftDeletedRowsToo(AccountDao dao) {
        var alive = seedAlive(dao, "alice", true, "Alice");
        var deleted = seedDeleted(dao, "carol", "Carol");

        assertThat(dao.findByIds(List.of(alive.getId(), deleted.getId())))
                .extracting(AccountPO::getUsername)
                .containsExactlyInAnyOrder("alice", "carol");
        assertThat(dao.findByIds(List.of())).isEmpty();
    }

    @Test
    void findDisplayNameByIdIgnoresSoftDelete(AccountDao dao) {
        var deleted = seedDeleted(dao, "carol", "Carol");

        assertEquals("Carol", dao.findDisplayNameById(deleted.getId()));
        assertNull(dao.findDisplayNameById(999L));
    }

    @Test
    void existsByUsernameIgnoresEnabledButNotSoftDelete(AccountDao dao) {
        seedAlive(dao, "bob", false, "Bob");
        seedDeleted(dao, "carol", "Carol");

        assertTrue(dao.existsByUsername("bob"));
        assertFalse(dao.existsByUsername("carol"));
        assertFalse(dao.existsByUsername("nobody"));
    }

    @Test
    void updatePasswordHashAndStatusRecordAudit(AccountDao dao) {
        var po = seedAlive(dao, "alice", true, "Alice");

        dao.updatePasswordHash(po.getId(), "hash-2", Auths.ADMIN);
        dao.updateStatus(po.getId(), AccountStatus.BLOCKED, Auths.ADMIN);

        var after = dao.findById(po.getId());
        assertEquals("hash-2", after.getPasswordHash());
        assertEquals(AccountStatus.BLOCKED, after.getStatus());
        assertEquals(Auths.ADMIN.identifier(), after.getUpdatedBy());
        assertNotNull(after.getUpdatedAt());
    }

    @Test
    void updateDisplayNameWritesThrough(AccountDao dao) {
        var po = seedAlive(dao, "alice", true, "Alice");

        assertEquals(1, dao.updateDisplayName(po.getId(), "Alice Liddell", Auths.ADMIN));

        var after = dao.findById(po.getId());
        assertEquals("Alice Liddell", after.getDisplayName());
        assertEquals(Auths.ADMIN.identifier(), after.getUpdatedBy());

        dao.deleteById(po.getId(), Auths.ADMIN);
        assertThat(dao.updateDisplayName(po.getId(), "Ghost", Auths.ADMIN)).isZero();
    }

    @Test
    void avatarRevisionGrowsByMagnitudeAndFlipsSignOnReset(AccountDao dao) {
        var po = seedAlive(dao, "alice", true, "Alice");
        assertEquals(0, dao.getAvatarRevision(po.getId()));

        dao.replaceAvatar(po.getId(), avatar(64), Auths.ADMIN);
        assertEquals(1, dao.getAvatarRevision(po.getId()));
        assertNotNull(dao.getAvatarMeta(po.getId()));

        dao.replaceAvatar(po.getId(), avatar(128), Auths.ADMIN);
        assertEquals(2, dao.getAvatarRevision(po.getId()));

                dao.resetAvatar(po.getId(), Auths.ADMIN);
        assertEquals(-3, dao.getAvatarRevision(po.getId()));
        assertNull(dao.getAvatarMeta(po.getId()));

        dao.replaceAvatar(po.getId(), avatar(64), Auths.ADMIN);
        assertEquals(4, dao.getAvatarRevision(po.getId()));
        assertNotNull(dao.getAvatarMeta(po.getId()));
    }

    @Test
    void updateAvatarMetaKeepsRevision(AccountDao dao) {
        var po = seedAlive(dao, "alice", true, "Alice");
        dao.replaceAvatar(po.getId(), avatar(64), Auths.ADMIN);

        dao.updateAvatarMeta(po.getId(), avatar(32), Auths.ADMIN);

        assertEquals(1, dao.getAvatarRevision(po.getId()));
        assertNotNull(dao.getAvatarMeta(po.getId()));
    }

    @Test
    void mfaSecretIsEnrolledBeforeItTurnsOnAndClearedWhenTurnedOff(AccountDao dao) {
        var po = seedAlive(dao, "alice", true, "Alice");
        var payload = new CipherPayload(KEY_REF, new CipherBlob("iv-1", "ct-1"));

        assertEquals(1, dao.updateMfaSecret(po.getId(), payload, Auths.ADMIN));
        var enrolled = dao.findById(po.getId());
        assertThat(enrolled.getMfaSecret()).isEqualTo(payload);
        assertThat(enrolled.getMfaSecret().keyRef()).isEqualTo(KEY_REF);
        // A pending enrollment must not gate the login yet.
        assertFalse(enrolled.getMfaEnabled());
        assertNull(enrolled.getMfaEnrolledAt());

        assertEquals(1, dao.enableMfa(po.getId(), Instant.now(), Auths.ADMIN));
        var enabled = dao.findById(po.getId());
        assertTrue(enabled.getMfaEnabled());
        assertNotNull(enabled.getMfaEnrolledAt());

        assertEquals(1, dao.disableMfa(po.getId(), Auths.ADMIN));
        var disabled = dao.findById(po.getId());
        assertFalse(disabled.getMfaEnabled());
        assertNull(disabled.getMfaSecret());
        assertNull(disabled.getMfaEnrolledAt());
        assertEquals(Auths.ADMIN.identifier(), disabled.getUpdatedBy());
    }

    @Test
    void deleteByIdIsSoftAndIdempotent(AccountDao dao) {
        var po = seedAlive(dao, "alice", true, "Alice");

        assertEquals(1, dao.deleteById(po.getId(), Auths.ADMIN));

        var after = dao.findById(po.getId());
        assertNotNull(after.getDeletedAt());
        assertEquals(Auths.ADMIN.identifier(), after.getDeletedBy());
        assertNull(dao.findValidById(po.getId()));

        assertThat(dao.deleteById(po.getId(), Auths.ADMIN)).isZero();
    }

    @Test
    void deleteByIdsSkipsAlreadyDeletedAndEmptyInput(AccountDao dao) {
        var first = seedAlive(dao, "alice", true, "Alice");
        var second = seedAlive(dao, "bob", true, "Bob");
        var deleted = seedDeleted(dao, "carol", "Carol");

        assertEquals(2, dao.deleteByIds(List.of(first.getId(), second.getId(), deleted.getId()), Auths.ADMIN));
        assertThat(dao.deleteByIds(List.of(), Auths.ADMIN)).isZero();
    }
}
