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
import org.febit.libci.platform.console.repository.dao.JobAttemptDao;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPO;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobAttemptAssemblerTest {

    @Mock
    private JobAttemptDao dao;
    @Mock
    private RunnerAssembler runnerAssembler;

    @InjectMocks
    private JobAttemptAssembler assembler;

    private static JobVO job(long id) {
        var po = new JobPO();
        po.setId(id);
        return JobVO.of(po);
    }

    private static JobAttemptPO attempt(long jobId) {
        var po = new JobAttemptPO();
        po.setId(UUID.randomUUID());
        po.setJobId(jobId);
        return po;
    }

    @Test
    void skipsTheLookupForAnEmptyInput() {
        assembler.fillAll(List.of());

        verifyNoInteractions(dao, runnerAssembler);
    }

    @Test
    void fillsTheLatestAttemptPerJob() {
        when(dao.listLatestByJobIds(List.of(1L, 2L))).thenReturn(List.of(attempt(1L), attempt(2L)));
        var jobs = List.of(job(1L), job(2L));

        assembler.fillAll(jobs);

        assertThat(jobs.get(0).getLatestAttempt()).isNotNull();
        assertThat(jobs.get(1).getLatestAttempt()).isNotNull();
        verify(runnerAssembler).fillAll(anyCollection());
    }
}
