/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.console.repository.dao.IssuedCredentialDao;
import org.febit.libci.platform.jmodel.po.IssuedCredentialPO;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IssuedCredentialRepoTest {

    @Mock
    private IssuedCredentialDao dao;

    @InjectMocks
    private IssuedCredentialRepo repo;

    @Test
    void listQueriesDelegateToDao() {
        var now = Instant.parse("2026-06-01T00:00:00Z");
        var before = Instant.parse("2027-01-01T00:00:00Z");
        var po = new IssuedCredentialPO();
        po.setId(42L);
        po.setName("token");
        po.setScopeType(IssuedCredentialScope.ACCOUNT);
        when(dao.listByScope(IssuedCredentialScope.ACCOUNT, "1")).thenReturn(List.of(po));
        when(dao.listExpiringWithin(now, before)).thenReturn(List.of(po));

        var byScope = repo.listByScope(IssuedCredentialScope.ACCOUNT, "1");
        assertThat(byScope).hasSize(1);
        assertThat(byScope.get(0).getId()).isEqualTo(42L);
        assertThat(byScope.get(0).getName()).isEqualTo("token");

        var expiring = repo.listExpiringWithin(now, before);
        assertThat(expiring).hasSize(1);
        assertThat(expiring.get(0).getScopeType()).isEqualTo(IssuedCredentialScope.ACCOUNT);
    }

    @Test
    void listActiveByScopeDropsRevokedCredentials() {
        var active = new IssuedCredentialPO();
        active.setId(42L);
        var revoked = new IssuedCredentialPO();
        revoked.setId(43L);
        revoked.setRevokedAt(Instant.parse("2026-06-01T00:00:00Z"));
        when(dao.listByScope(IssuedCredentialScope.GIT_REPO, "9101")).thenReturn(List.of(active, revoked));

        var result = repo.listActiveByScope(IssuedCredentialScope.GIT_REPO, "9101");

        assertThat(result).containsExactly(active);
    }
}
