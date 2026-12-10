/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.console.repository.dao.AccountDao;
import org.febit.libci.platform.jmodel.po.AccountPO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SubjectNamesTest {

    private final AccountDao accountDao = mock(AccountDao.class);
    private final SubjectNames subjectNames = new SubjectNames(accountDao);

    private static AccountPO account(long id, String displayName) {
        var po = new AccountPO();
        po.setId(id);
        po.setDisplayName(displayName);
        return po;
    }

    @Test
    void resolvesAccountAndBotNamesAndFallsBackToIdentity() {
        when(accountDao.findByIds(anyCollection())).thenReturn(List.of(
                account(7L, "Alice"),
                account(8L, "Robot")));

        var names = subjectNames.displayNames(List.of("user:7", "bot:8", "user:9"));

        assertThat(names)
                .containsEntry("user:7", "Alice")
                .containsEntry("bot:8", "Robot")
                .containsEntry("user:9", "user:9");
    }

    @Test
    void resolvesNonAccountScopes() {
        var names = subjectNames.displayNames(List.of(
                "git_webhook:octocat", "user:system", "user:anonymous", "internal:0", "runner:3", "runner:9"));

        assertThat(names)
                .containsEntry("git_webhook:octocat", "octocat")
                .containsEntry("user:system", "system")
                .containsEntry("user:anonymous", "anonymous")
                .containsEntry("internal:0", "Internal Service")
                .containsEntry("runner:3", "Runner #3")
                .containsEntry("runner:9", "Runner #9");
    }

    @Test
    void keepsLegacyValuesUnchanged() {
        assertThat(subjectNames.displayName("alice")).isEqualTo("alice");
        assertThat(subjectNames.displayName("张三")).isEqualTo("张三");
    }

    @Test
    void blankOrMissingIdentityIsNull() {
        assertThat(subjectNames.displayName(null)).isNull();
        assertThat(subjectNames.displayName("  ")).isNull();
    }
}
