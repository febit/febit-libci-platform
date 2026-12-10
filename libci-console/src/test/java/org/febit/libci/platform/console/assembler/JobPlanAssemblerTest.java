/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.console.model.job.JobVO;
import org.febit.libci.platform.console.repository.dao.JobPlanDao;
import org.febit.libci.platform.jmodel.po.JobPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobPlanAssemblerTest {

    @Mock
    private JobPlanDao dao;

    @InjectMocks
    private JobPlanAssembler assembler;

    private static JobVO job(long id, Long jobPlanId) {
        var po = new JobPO();
        po.setId(id);
        po.setJobPlanId(jobPlanId);
        return JobVO.of(po);
    }

    private static JobPlanPO plan(long id) {
        var po = new JobPlanPO();
        po.setId(id);
        return po;
    }

    @Test
    void skipsTheLookupWhenNoRowCarriesAPlanId() {
        var jobs = List.of(job(1L, null));

        assembler.fillAll(jobs);

        assertThat(jobs.getFirst().getJobPlan()).isNull();
        verifyNoInteractions(dao);
    }

    @Test
    void fillsTheSharedPlanOnce() {
        when(dao.listByIds(List.of(100L))).thenReturn(List.of(plan(100L)));
        var jobs = List.of(job(1L, 100L), job(2L, 100L), job(3L, null));

        assembler.fillAll(jobs);

        assertThat(jobs.get(0).getJobPlan()).isNotNull();
        assertThat(jobs.get(1).getJobPlan()).isSameAs(jobs.get(0).getJobPlan());
        assertThat(jobs.get(2).getJobPlan()).isNull();
        verify(dao).listByIds(List.of(100L));
    }
}
