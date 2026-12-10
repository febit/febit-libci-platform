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

import org.febit.libci.platform.console.model.job.JobFilter;
import org.febit.libci.platform.console.repository.dao.JobDao;
import org.febit.libci.platform.jmodel.po.JobPO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobRepoTest {

    @Mock
    private JobDao dao;

    @InjectMocks
    private JobRepo repo;

    private static JobPO job(long id, Long jobPlanId) {
        var po = new JobPO();
        po.setId(id);
        po.setJobPlanId(jobPlanId);
        return po;
    }

    @Test
    void requireThrowsWhenTheJobIsMissing() {
        when(dao.findById(9L)).thenReturn(null);

        assertThatThrownBy(() -> repo.require(9L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void listReturnsTheStoredRows() {
        var rows = List.of(job(1L, 100L), job(2L, 200L));
        when(dao.listBy(any(SearchForm.class))).thenReturn(rows);

        assertThat(repo.list(new JobFilter())).isSameAs(rows);
    }

    @Test
    void listWithoutRowsReturnsEmpty() {
        when(dao.listBy(any(SearchForm.class))).thenReturn(List.of());

        assertThat(repo.list(new JobFilter())).isEmpty();
    }

    @Test
    void findProjectIdByIdPassesTheNullableResultThrough() {
        when(dao.findProjectIdById(1L)).thenReturn(null);

        assertThat(repo.findProjectIdById(1L)).isNull();
    }

    @Test
    void searchReturnsThePageFromTheDao() {
        var rows = List.of(job(1L, 100L));
        var page = Page.of(1, 20, 1, rows);
        when(dao.page(any(Pagination.class), any(SearchForm.class))).thenReturn(page);

        assertThat(repo.search(Pagination.of(1, 20), new JobFilter())).isSameAs(page);
    }
}
