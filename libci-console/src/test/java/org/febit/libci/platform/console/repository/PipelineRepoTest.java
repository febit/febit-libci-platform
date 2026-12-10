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

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.console.model.pipeline.PipelineFilter;
import org.febit.libci.platform.console.repository.dao.PipelineDao;
import org.febit.libci.platform.jmodel.po.PipelinePO;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PipelineRepoTest {

    @Mock
    private PipelineDao dao;

    @InjectMocks
    private PipelineRepo repo;

    private static PipelinePO pipeline(long id) {
        var po = new PipelinePO();
        po.setId(id);
        po.setIid(1);
        po.setStatusRevision(0L);
        po.setStageCount(0);
        return po;
    }

    @Test
    void requireThrowsWhenThePipelineIsMissing() {
        when(dao.findById(9L)).thenReturn(null);

        assertThatThrownBy(() -> repo.require(9L)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> repo.require(PipelineStub.of(9L))).isInstanceOf(BusinessException.class);
    }

    @Test
    void findProjectIdByIdPassesTheNullableResultThrough() {
        when(dao.findProjectIdById(1L)).thenReturn(null);

        assertThat(repo.findProjectIdById(1L)).isNull();
    }

    @Test
    void requireReturnsTheStoredRow() {
        var po = pipeline(1L);
        when(dao.findById(1L)).thenReturn(po);

        assertThat(repo.require(1L)).isSameAs(po);
        assertThat(repo.require(PipelineStub.of(1L))).isSameAs(po);
    }

    @Test
    void findIsANullableLookup() {
        when(dao.findById(1L)).thenReturn(null);

        assertThat(repo.find(PipelineStub.of(1L))).isNull();
    }

    @Test
    void searchReturnsThePageFromTheDao() {
        var rows = List.of(pipeline(1L));
        var page = Page.of(1, 20, 1, rows);
        when(dao.page(any(Pagination.class), any(SearchForm.class))).thenReturn(page);

        assertThat(repo.search(Pagination.of(1, 20), new PipelineFilter())).isSameAs(page);
    }

    @Test
    void statusCountsSummarisesTheDaoCounters() {
        when(dao.countByStatus(1L, null)).thenReturn(Map.of(
                PipelineStatus.RUNNING, 2,
                PipelineStatus.SUCCESS, 3));

        var stats = repo.statusCounts(1L, null);

        assertThat(stats).containsEntry(PipelineStatus.RUNNING, 2)
                .containsEntry(PipelineStatus.SUCCESS, 3);
    }
}
