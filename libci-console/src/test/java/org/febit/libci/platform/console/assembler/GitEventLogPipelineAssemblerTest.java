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

import org.febit.libci.platform.console.model.git.GitEventLogVO;
import org.febit.libci.platform.console.repository.dao.PipelineDao;
import org.febit.libci.platform.console.repository.dao.PipelinePlanDao;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitEventLogPipelineAssemblerTest {

    private static final Long REPO_ID = 9101L;
    private static final UUID EVENT_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    @Mock
    private PipelinePlanDao planDao;

    @Mock
    private PipelineDao pipelineDao;

    @InjectMocks
    private GitEventLogPipelineAssembler assembler;

    private static GitEventLogVO delivery(Long repoId, UUID eventId) {
        var vo = new GitEventLogVO();
        vo.setRepoId(repoId);
        vo.setTraceId(eventId);
        return vo;
    }

    private static PipelinePlanPO plan(long id, String eventId) {
        var po = new PipelinePlanPO();
        po.setId(id);
        po.setEventId(eventId);
        return po;
    }

    private static PipelinePO pipeline(long id, long planId, int iid) {
        var po = new PipelinePO();
        po.setId(id);
        po.setPlanId(planId);
        po.setIid(iid);
        return po;
    }

    @Test
    void fillsTheFirstPipelineOfTheEventPlan() {
        var row = delivery(REPO_ID, EVENT_ID);
        when(planDao.listByEventIds(REPO_ID, Set.of(EVENT_ID.toString())))
                .thenReturn(List.of(plan(11L, EVENT_ID.toString())));
        when(pipelineDao.listByPlanIds(Set.of(11L)))
                .thenReturn(List.of(pipeline(21L, 11L, 1), pipeline(22L, 11L, 2)));

        assembler.fillAll(List.of(row));

        assertNotNull(row.getPipeline());
        assertEquals(21L, row.getPipeline().getId());
        assertEquals(1, row.getPipeline().getIid());
    }

    @Test
    void leavesPipelineEmptyWhenPlanIsMissing() {
        var row = delivery(REPO_ID, EVENT_ID);
        when(planDao.listByEventIds(REPO_ID, Set.of(EVENT_ID.toString()))).thenReturn(List.of());

        assembler.fillAll(List.of(row));

        assertNull(row.getPipeline());
    }

    @Test
    void skipsRowsWithoutEvent() {
        assembler.fillAll(List.of(delivery(REPO_ID, null)));

        verifyNoInteractions(planDao, pipelineDao);
    }

    @Test
    void skipsEmptyInput() {
        assembler.fillAll(List.of());

        verifyNoInteractions(planDao, pipelineDao);
    }
}
