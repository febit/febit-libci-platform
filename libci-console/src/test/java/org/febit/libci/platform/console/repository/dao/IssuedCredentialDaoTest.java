/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.lang.protocol.Pagination;
import org.jooq.exception.DataAccessException;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.boot.credential.IssuedCredentialCheckerImpl;
import org.febit.libci.platform.boot.credential.IssuedCredentialRegistryImpl;
import org.febit.libci.platform.boot.credential.repository.IssuedCredentialLedgerDao;
import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialIssuance;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.console.model.iam.IssuedCredentialFilter;
import org.febit.libci.platform.jmodel.po.IssuedCredentialPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@RealPostgresTest
class IssuedCredentialDaoTest {

    private static IssuedCredentialIssuance runnerIssuance(String name) {
        return IssuedCredentialIssuance.builder()
                .subjectType(IssuedCredentialSubjectType.RUNNER)
                .subjectId("7")
                .rotationGroup("runner:7")
                .name(name)
                .expiresAt(Instant.parse("2027-12-01T00:00:00Z"))
                .build();
    }

    @Test
    void insertPersistsSubjectTypeAndScope(IssuedCredentialDao dao) {
        var po = SeedData.insertOne(dao, """
                {"subjectType": "WEBHOOK", "subjectId": "42", "scopeType": "GIT_REPO",
                 "scopeId": "9101", "name": "push",
                 "expiresAt": "2026-12-01T00:00:00Z"}
                """);

        var found = dao.findById(po.getId());
        assertThat(found.getSubjectType()).isEqualTo(IssuedCredentialSubjectType.WEBHOOK);
        assertThat(found.getScopeType()).isEqualTo(IssuedCredentialScope.GIT_REPO);
        assertThat(found.getSubjectId()).isEqualTo("42");
        assertThat(found.getName()).isEqualTo("push");
    }

    @Test
    void listByScopeReturnsOnlyCredentialsOfThatScope(IssuedCredentialDao dao) {
        var scopeId = "9101";
        var first = SeedData.insertOne(dao, """
                {"subjectType": "WEBHOOK", "subjectId": "42", "scopeType": "GIT_REPO",
                 "scopeId": "9101", "name": "push",
                 "expiresAt": "2026-12-01T00:00:00Z"}
                """);
        SeedData.insertOne(dao, """
                {"subjectType": "ACCOUNT", "subjectId": "1", "scopeType": "ACCOUNT", "scopeId": "1", "name": "ci-pull",
                 "expiresAt": "2026-12-01T00:00:00Z"}
                """);

        var rows = dao.listByScope(IssuedCredentialScope.GIT_REPO, scopeId);

        assertThat(rows).extracting(IssuedCredentialPO::getId).containsExactly(first.getId());
    }

    @Test
    void listExpiringWithinReturnsOnlyCredentialsInsideWindow(IssuedCredentialDao dao) {
        var soon = SeedData.insertOne(dao, """
                {"subjectType": "ACCOUNT", "subjectId": "1", "scopeType": "ACCOUNT", "scopeId": "1", "name": "soon",
                 "expiresAt": "2026-12-01T00:00:00Z"}
                """);
        SeedData.insertOne(dao, """
                {"subjectType": "ACCOUNT", "subjectId": "2", "scopeType": "ACCOUNT", "scopeId": "2", "name": "later",
                 "expiresAt": "2036-12-01T00:00:00Z"}
                """);
        SeedData.insertOne(dao, """
                {"subjectType": "ACCOUNT", "subjectId": "3", "scopeType": "ACCOUNT", "scopeId": "3", "name": "expired",
                 "expiresAt": "2020-01-01T00:00:00Z"}
                """);

        var rows = dao.listExpiringWithin(
                Instant.parse("2026-06-01T00:00:00Z"),
                Instant.parse("2027-01-01T00:00:00Z")
        );

        assertThat(rows).extracting(IssuedCredentialPO::getId).containsExactly(soon.getId());
    }

    @Test
    void rotationGroupRejectsASecondActiveGeneration(IssuedCredentialDao dao) {
        SeedData.insertOne(dao, """
                {"subjectType": "RUNNER", "subjectId": "7", "rotationGroup": "runner:7", "name": "first",
                 "expiresAt": "2026-12-01T00:00:00Z"}
                """);

        assertThatThrownBy(() -> SeedData.insertOne(dao, """
                {"subjectType": "RUNNER", "subjectId": "7", "rotationGroup": "runner:7", "name": "second",
                 "expiresAt": "2027-12-01T00:00:00Z"}
                """))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("uk_issued_credential_rotation_group");
    }

    @Test
    void revokedGenerationAllowsTheNextOneInTheSameGroup(
            IssuedCredentialDao dao, IssuedCredentialLedgerDao ledgerDao) {
        var first = SeedData.insertOne(dao, """
                {"subjectType": "RUNNER", "subjectId": "7", "rotationGroup": "runner:7", "name": "first",
                 "expiresAt": "2026-12-01T00:00:00Z"}
                """);
        ledgerDao.revoke(first.getId(), Auths.SYSTEM);

        assertThatCode(() -> SeedData.insertOne(dao, """
                {"subjectType": "RUNNER", "subjectId": "7", "rotationGroup": "runner:7", "name": "second",
                 "expiresAt": "2027-12-01T00:00:00Z"}
                """)).doesNotThrowAnyException();
    }

    @Test
    void independentCredentialsAllowMultipleActiveRows(IssuedCredentialDao dao) {
        SeedData.insertOne(dao, """
                {"subjectType": "WEBHOOK", "subjectId": "42", "name": "first",
                 "expiresAt": "2026-12-01T00:00:00Z"}
                """);

        assertThatCode(() -> SeedData.insertOne(dao, """
                {"subjectType": "WEBHOOK", "subjectId": "42", "name": "second",
                 "expiresAt": "2027-12-01T00:00:00Z"}
                """)).doesNotThrowAnyException();
    }

    @Test
    void supersedeRevokesOnlyThePreviousGeneration(
            IssuedCredentialDao dao, IssuedCredentialLedgerDao ledgerDao) {
        var registry = new IssuedCredentialRegistryImpl(
                ledgerDao, new IssuedCredentialCheckerImpl(ledgerDao), Auths.SYSTEM);
        var firstId = ledgerDao.nextId();
        registry.supersede(firstId, runnerIssuance("first"));
        var secondId = ledgerDao.nextId();
        registry.supersede(secondId, runnerIssuance("second"));

        assertThat(dao.findById(firstId).getRevokedAt()).isNotNull();
        assertThat(dao.findById(secondId).getRevokedAt()).isNull();
        assertThat(dao.findById(secondId).getRotationGroup()).isEqualTo("runner:7");
    }

    @Test
    void revokeMarksCredentialAndIsIdempotent(IssuedCredentialDao dao, IssuedCredentialLedgerDao ledgerDao) {
        var po = SeedData.insertOne(dao, """
                {"subjectType": "ACCOUNT", "subjectId": "1", "scopeType": "ACCOUNT", "scopeId": "1", "name": "ci-pull",
                 "expiresAt": "2026-12-01T00:00:00Z"}
                """);

        assertThat(ledgerDao.revoke(po.getId(), Auths.SYSTEM)).isEqualTo(1);
        var first = dao.findById(po.getId());
        assertThat(first.getRevokedBy()).isEqualTo(Auths.SYSTEM.identifier());
        assertThat(first.getRevokedAt()).isNotNull();
        assertThat(ledgerDao.revoke(po.getId(), Auths.SYSTEM)).isZero();
        assertThat(dao.findById(po.getId()).getRevokedAt()).isEqualTo(first.getRevokedAt());
    }

    @Test
    void revokeByScopeMarksAllActiveCredentialsRegardlessOfSubject(
            IssuedCredentialDao dao, IssuedCredentialLedgerDao ledgerDao) {
        var runner = SeedData.insertOne(dao, """
                {"subjectType": "RUNNER", "subjectId": "7", "scopeType": "PROJECT", "scopeId": "42",
                 "name": "runner-7", "expiresAt": "2026-12-01T00:00:00Z"}
                """);
        var webhook = SeedData.insertOne(dao, """
                {"subjectType": "WEBHOOK", "subjectId": "9", "scopeType": "PROJECT", "scopeId": "42",
                 "name": "hook", "expiresAt": "2026-12-01T00:00:00Z"}
                """);
        var other = SeedData.insertOne(dao, """
                {"subjectType": "RUNNER", "subjectId": "8", "scopeType": "PROJECT", "scopeId": "43",
                 "name": "runner-8", "expiresAt": "2026-12-01T00:00:00Z"}
                """);

        assertThat(ledgerDao.revokeByScope(IssuedCredentialScope.PROJECT, "42", Auths.SYSTEM)).isEqualTo(2);

        assertThat(dao.findById(runner.getId()).getRevokedAt()).isNotNull();
        assertThat(dao.findById(webhook.getId()).getRevokedBy()).isEqualTo(Auths.SYSTEM.identifier());
        assertThat(dao.findById(other.getId()).getRevokedAt()).isNull();
    }

    @Test
    void revokeBySubjectMarksAllActiveCredentialsOfThatSubject(
            IssuedCredentialDao dao, IssuedCredentialLedgerDao ledgerDao) {
        SeedData.insertOne(dao, """
                {"subjectType": "RUNNER", "subjectId": "7", "name": "runner-7",
                 "expiresAt": "2026-12-01T00:00:00Z"}
                """);
        SeedData.insertOne(dao, """
                {"subjectType": "RUNNER", "subjectId": "7", "name": "runner-7",
                 "expiresAt": "2027-12-01T00:00:00Z"}
                """);
        var other = SeedData.insertOne(dao, """
                {"subjectType": "RUNNER", "subjectId": "8", "name": "runner-8",
                 "expiresAt": "2026-12-01T00:00:00Z"}
                """);

        assertThat(ledgerDao.revokeBySubject(IssuedCredentialSubjectType.RUNNER, "7", Auths.SYSTEM)).isEqualTo(2);
        assertThat(dao.findById(other.getId()).getRevokedAt()).isNull();
    }

    @Test
    void listExpiringWithinExcludesRevoked(
            IssuedCredentialDao dao, IssuedCredentialLedgerDao ledgerDao) {
        var active = SeedData.insertOne(dao, """
                {"subjectType": "ACCOUNT", "subjectId": "1", "scopeType": "ACCOUNT", "scopeId": "1", "name": "active",
                 "expiresAt": "2026-12-01T00:00:00Z"}
                """);
        var revoked = SeedData.insertOne(dao, """
                {"subjectType": "ACCOUNT", "subjectId": "2", "scopeType": "ACCOUNT", "scopeId": "2", "name": "revoked",
                 "expiresAt": "2026-12-01T00:00:00Z"}
                """);
        ledgerDao.revoke(revoked.getId(), Auths.SYSTEM);

        var rows = dao.listExpiringWithin(
                Instant.parse("2026-06-01T00:00:00Z"),
                Instant.parse("2027-01-01T00:00:00Z")
        );

        assertThat(rows).extracting(IssuedCredentialPO::getId).containsExactly(active.getId());
    }

    @Test
    void searchFiltersBySigningKeyId(IssuedCredentialDao dao) {
        var oldKey = SeedData.insertOne(dao, """
                {"subjectType": "ACCOUNT", "subjectId": "1", "name": "old-key",
                 "expiresAt": "2026-12-01T00:00:00Z", "signingKeyId": "es1"}
                """);
        SeedData.insertOne(dao, """
                {"subjectType": "ACCOUNT", "subjectId": "2", "name": "new-key",
                 "expiresAt": "2026-12-01T00:00:00Z", "signingKeyId": "es2"}
                """);

        var filter = new IssuedCredentialFilter();
        filter.setSigningKeyId("es1");

        var rows = dao.page(Pagination.of(1, 20), filter).getRows();

        assertThat(rows).extracting(IssuedCredentialPO::getId).containsExactly(oldKey.getId());
    }
}
