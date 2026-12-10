/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.common.jooq.SearchForm;
import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.console.model.commit.GitCommitFilter;
import org.febit.libci.platform.console.repository.dao.GitCommitDao;
import org.febit.libci.platform.jmodel.po.GitCommitPO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitCommitRepoTest {

    @Mock
    private GitCommitDao dao;

    @InjectMocks
    private GitCommitRepo repo;

    private static GitCommitPO commit() {
        var po = new GitCommitPO();
        po.setId(1L);
        po.setSha("abcdef1234");
        po.setShortSha("abcdef");
        po.setTitle("feat: something");
        return po;
    }

    @Test
    void requireThrowsWhenTheCommitIsMissing() {
        when(dao.findById(9L)).thenReturn(null);

        assertThatThrownBy(() -> repo.require(9L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void requireReturnsTheStoredRow() {
        var po = commit();
        when(dao.findById(1L)).thenReturn(po);

        assertThat(repo.require(1L)).isSameAs(po);
    }

    @Test
    void searchReturnsTheStoredRows() {
        when(dao.page(any(Pagination.class), any(SearchForm.class)))
                .thenReturn(Page.of(1, 20, 1, List.of(commit())));

        var page = repo.search(Pagination.of(1, 20), new GitCommitFilter());

        assertThat(page.getRows())
                .extracting(GitCommitPO::getSha)
                .containsExactly("abcdef1234");
    }
}
