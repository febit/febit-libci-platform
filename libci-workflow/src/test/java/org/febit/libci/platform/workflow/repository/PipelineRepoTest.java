/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.operation.ActorImpl;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.workflow.repository.dao.PipelineDao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PipelineRepoTest {

    private static final Long PROJECT_ID = 11L;
    private static final Long PLAN_ID = 21L;
    private static final Long REPO_ID = 9101L;

    @Mock
    private Actor actor;
    @Mock
    private PipelineDao dao;
    @InjectMocks
    private PipelineRepo repo;

    private static PipelinePlanPO plan() {
        var plan = new PipelinePlanPO();
        plan.setId(PLAN_ID);
        plan.setProjectId(PROJECT_ID);
        plan.setGitRepoId(REPO_ID);
        plan.setStageCount(2);
        return plan;
    }

    private static Actor actor(String identifier) {
        return new ActorImpl(ActorType.USER, identifier, null);
    }

    @Test
    void recordsActorIdentityNotDisplayName() {
        when(actor.unwrap()).thenReturn(actor("user:7"));
        when(dao.nextIid(PROJECT_ID)).thenReturn(1);

        var po = repo.create(plan());

        assertEquals("user:7", po.getTriggeredBy());
    }

    @Test
    void recordsBareIdentifierUnchanged() {
        when(actor.unwrap()).thenReturn(actor("zhangsan"));
        when(dao.nextIid(PROJECT_ID)).thenReturn(1);

        assertEquals("zhangsan", repo.create(plan()).getTriggeredBy());
    }

    @Test
    void leavesTriggeredByBlankWithoutActor() {
        when(dao.nextIid(PROJECT_ID)).thenReturn(1);

        assertEquals("", repo.create(plan()).getTriggeredBy());
    }
}
