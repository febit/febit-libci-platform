/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.job.JobVar;
import org.febit.libci.platform.console.repository.dao.JobPlanDao;
import org.febit.libci.platform.jmodel.po.JobPlanPO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobPlanRepoTest {

    @Mock
    private JobPlanDao dao;

    @InjectMocks
    private JobPlanRepo repo;

    private static JobPlanPO plan(long id, String slug) {
        var po = new JobPlanPO();
        po.setId(id);
        po.setIid((int) id);
        po.setSlug(slug);
        po.setName(slug);
        return po;
    }

    @Test
    void requireThrowsWhenThePlanIsMissing() {
        when(dao.findById(9L)).thenReturn(null);

        assertThatThrownBy(() -> repo.require(9L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void requireReturnsTheStoredRow() {
        var po = plan(1L, "build");
        when(dao.findById(1L)).thenReturn(po);

        assertThat(repo.require(1L)).isSameAs(po);
    }

    @Test
    void requireByJobIdThrowsWhenTheJobIsMissing() {
        when(dao.findByJobId(9L)).thenReturn(null);

        assertThatThrownBy(() -> repo.requireByJobId(9L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void listVarsByJobIdMapsThePlanVars() {
        var po = plan(1L, "build");
        po.setVars(List.of(JobVar.of("PLAIN", "p")));
        when(dao.findByJobId(7L)).thenReturn(po);

        assertThat(repo.listVarsByJobId(7L))
                .extracting(JobVar::key)
                .containsExactly("PLAIN");
    }

    @Test
    void findProjectIdByIdIsANullablePassThrough() {
        when(dao.findProjectIdById(1L)).thenReturn(null);
        when(dao.findProjectIdById(2L)).thenReturn(42L);

        assertThat(repo.findProjectIdById(1L)).isNull();
        assertThat(repo.findProjectIdById(2L)).isEqualTo(42L);
    }

    @Test
    void listLiteByIdsMapsEveryRow() {
        when(dao.listByIds(List.of(1L, 2L))).thenReturn(List.of(plan(1L, "build"), plan(2L, "test")));

        assertThat(repo.listLiteByIds(List.of(1L, 2L)))
                .extracting(JobPlanPO::getSlug)
                .containsExactly("build", "test");
    }

    @Test
    void listByPipelinePlanIdKeepsTheDaoOrder() {
        when(dao.listByPipelinePlanId(10L))
                .thenReturn(List.of(plan(2L, "test"), plan(1L, "build")));

        assertThat(repo.listByPipelinePlanId(10L))
                .extracting(JobPlanPO::getSlug)
                .containsExactly("test", "build");
    }
}
