/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.auth.PermissionCodes;
import org.febit.libci.platform.test.db.RealPostgresTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class AccountPermissionDaoTest {

    @Test
    void relateGrantsCodesAndIgnoresDuplicates(AccountPermissionDao dao) {
        dao.relate(1L, List.of("a", "b"), Auths.ADMIN);

        assertThat(dao.listCodesByAccount(1L)).containsExactlyInAnyOrder("a", "b");

        dao.relate(1L, List.of("a"), Auths.ADMIN);

        assertThat(dao.listCodesByAccount(1L)).hasSize(2);
    }

    @Test
    void relateOnEmptyInputIsNoop(AccountPermissionDao dao) {
        dao.relate(1L, List.of(), Auths.ADMIN);

        assertThat(dao.listCodesByAccount(1L)).isEmpty();
    }

    @Test
    void unrelateRemovesOnlyListedCodesOfThatAccount(AccountPermissionDao dao) {
        dao.relate(1L, List.of("a", "b"), Auths.ADMIN);
        dao.relate(2L, List.of("a"), Auths.ADMIN);

        dao.unrelate(1L, List.of("a"));

        assertThat(dao.listCodesByAccount(1L)).containsExactly("b");
        assertThat(dao.listCodesByAccount(2L)).containsExactly("a");
    }

    @Test
    void unrelateOnEmptyInputIsNoop(AccountPermissionDao dao) {
        dao.relate(1L, List.of("a"), Auths.ADMIN);

        dao.unrelate(1L, List.of());

        assertThat(dao.listCodesByAccount(1L)).containsExactly("a");
    }

    @Test
    void fullRelateLeavesExactlyTheGivenCodes(AccountPermissionDao dao) {
        dao.relate(1L, List.of("a", "b", "c"), Auths.ADMIN);

        dao.fullRelate(1L, List.of("b", "d"), Auths.ADMIN);

        assertThat(dao.listCodesByAccount(1L)).containsExactlyInAnyOrder("b", "d");
    }

    @Test
    void fullRelateOnEmptyInputRevokesEveryCode(AccountPermissionDao dao) {
        dao.relate(1L, List.of("a", "b"), Auths.ADMIN);

        dao.fullRelate(1L, List.of(), Auths.ADMIN);

        assertThat(dao.listCodesByAccount(1L)).isEmpty();
    }

    @Test
    void hasAdminOtherThanLooksForAnAdminBesidesTheGivenAccount(AccountPermissionDao dao) {
                assertFalse(dao.hasAdminOtherThan(201L));
        assertTrue(dao.hasAdminOtherThan(202L));

        dao.relate(1L, List.of(PermissionCodes.ADMIN), Auths.ADMIN);

        assertTrue(dao.hasAdminOtherThan(201L));
    }

    @Test
    void hasAnyPermissionMatchesAnyListedCode(AccountPermissionDao dao) {
        dao.relate(1L, List.of("a"), Auths.ADMIN);

        assertTrue(dao.hasAnyPermission(1L, List.of("a")));
        assertTrue(dao.hasAnyPermission(1L, List.of("a", "b")));
        assertFalse(dao.hasAnyPermission(1L, List.of("b")));
        assertFalse(dao.hasAnyPermission(1L, List.of()));
        assertFalse(dao.hasAnyPermission(9L, List.of("a")));
    }
}
