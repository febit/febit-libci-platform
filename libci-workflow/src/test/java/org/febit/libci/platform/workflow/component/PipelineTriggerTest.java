/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.engine.model.plan.JobPlan;
import org.febit.libci.engine.model.plan.PipelinePlan;
import org.febit.libci.engine.model.plan.StagePlan;
import org.febit.libci.engine.var.VarsHeap;
import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.domain.pipeline.PipelineSource;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.workflow.contract.model.PipelineTriggerParams;
import org.febit.libci.platform.workflow.lifecycle.PipelineLifecycle;
import org.febit.libci.platform.workflow.repository.PipelinePlanRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.service.PipelineVarsService;

import java.util.List;

import static org.febit.libci.engine.predefined.Predefined.CI_CONFIG_PATH;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PipelineTriggerTest {

    private static final Long REPO_ID = 9101L;
    private static final String CONFIG = "ci/main.yaml";
    private static final long PLAN_ID = 21L;
    private static final long PIPELINE_ID = 7L;

    @Mock
    private Activities activities;
    @Mock
    private PipelineLifecycle lifecycle;
    @Mock
    private PipelineInitializer initializer;
    @Mock
    private PipelineRepo repo;
    @Mock
    private PipelinePlanRepo planRepo;
    @Mock
    private PipelineVarsService varsService;
    @Mock
    private PipelineComposer pipelineComposer;

    @InjectMocks
    private PipelineTrigger trigger;

    private static PipelineTriggerParams form() {
        return PipelineTriggerParams.builder()
                .gitRepoId(REPO_ID)
                .ref("refs/heads/main")
                .source(PipelineSource.API)
                .build();
    }

    private static VarsHeap<?> inputs() {
        var vars = Vars.initial();
        CI_CONFIG_PATH.set(vars, CONFIG);
        return vars;
    }

    private static PipelinePlan planWithoutStages() {
        var plan = mock(PipelinePlan.class);
        when(plan.stages()).thenReturn(List.of());
        return plan;
    }

    private static PipelinePlan planWithStagesWithoutJobs() {
        var plan = mock(PipelinePlan.class);
        when(plan.stages()).thenReturn(List.of(mock(StagePlan.class)));
        when(plan.jobs()).thenReturn(List.of());
        return plan;
    }

    private static PipelinePlan completePlan() {
        var plan = mock(PipelinePlan.class);
        when(plan.stages()).thenReturn(List.of(mock(StagePlan.class)));
        when(plan.jobs()).thenReturn(List.of(mock(JobPlan.class)));
        return plan;
    }

    private static PipelinePlanPO planPo() {
        var po = new PipelinePlanPO();
        po.setId(PLAN_ID);
        po.setName("Deploy");
        po.setRef("refs/heads/main");
        po.setSource(PipelineSource.API);
        po.setProjectId(5L);
        return po;
    }

    private static PipelinePO pipelinePo() {
        var po = new PipelinePO();
        po.setId(PIPELINE_ID);
        po.setIid(3);
        po.setPlanId(PLAN_ID);
        po.setProjectId(5L);
        po.setStatus(PipelineStatus.CREATED);
        return po;
    }

    private void arrangeAssemblers(PipelinePlan plan) {
        doReturn(inputs()).when(varsService).assemble(any());
        when(pipelineComposer.compose(any())).thenReturn(plan);
    }

    @Test
    void trigger_rejectsPlanWithoutStages() {
        arrangeAssemblers(planWithoutStages());

        var response = trigger.trigger(form());

        assertTrue(response.isFailed());
        verify(initializer, never()).savePlan(any(), any());
    }

    @Test
    void trigger_rejectsPlanWithoutJobs() {
        arrangeAssemblers(planWithStagesWithoutJobs());

        var response = trigger.trigger(form());

        assertTrue(response.isFailed());
        verify(initializer, never()).savePlan(any(), any());
    }

    @Test
    void trigger_persistsPlanThenStartsPipeline() {
        arrangeAssemblers(completePlan());
        when(initializer.savePlan(any(), any())).thenReturn(new PipelineInitializer.SaveResult(planPo(), true));
        when(initializer.init(PLAN_ID)).thenReturn(pipelinePo());
        var stub = PipelineStub.of(PIPELINE_ID);
        when(lifecycle.trigger(any())).thenReturn(IResponse.ok(stub));

        var response = trigger.trigger(form());

        assertFalse(response.isFailed());
        assertEquals(stub, response.getData());
        verify(initializer).savePlan(any(), any());
        verify(initializer).init(PLAN_ID);
        verify(lifecycle).trigger(any());
        verify(activities).publishAfterCommit(any());
    }

    @Test
    void trigger_propagatesLifecycleFailureWithoutActivity() {
        arrangeAssemblers(completePlan());
        when(initializer.savePlan(any(), any())).thenReturn(new PipelineInitializer.SaveResult(planPo(), true));
        when(initializer.init(PLAN_ID)).thenReturn(pipelinePo());
        when(lifecycle.trigger(any())).thenReturn(IResponse.failed("TRIGGER_FAILED", "boom"));

        var response = trigger.trigger(form());

        assertTrue(response.isFailed());
        verify(activities, never()).publishAfterCommit(any());
    }

    @Test
    void trigger_skipsWhenExclusiveAndPlanReused() {
        arrangeAssemblers(completePlan());
        var form = PipelineTriggerParams.builder()
                .gitRepoId(REPO_ID)
                .ref("refs/heads/main")
                .source(PipelineSource.API)
                .traceIdExclusive(true)
                .build();
        when(initializer.savePlan(any(), any())).thenReturn(new PipelineInitializer.SaveResult(planPo(), false));

        var response = trigger.trigger(form);

        assertFalse(response.isFailed());
        assertNull(response.getData());
        verify(initializer).savePlan(any(), any());
        verify(initializer, never()).init(anyLong());
        verify(lifecycle, never()).trigger(any());
        verify(activities, never()).publishAfterCommit(any());
    }

    @Test
    void rerun_rejectsPipelineStillInProgress() {
        var prev = pipelinePo();
        prev.setStatus(PipelineStatus.RUNNING);
        when(repo.require(any())).thenReturn(prev);

        var response = trigger.rerun(PipelineStub.of(PIPELINE_ID));

        assertTrue(response.isFailed());
        verify(initializer, never()).init(anyLong());
        verify(lifecycle, never()).trigger(any());
    }

    @Test
    void rerun_reusesExistingPlan() {
        var prev = pipelinePo();
        prev.setStatus(PipelineStatus.SUCCESS);
        when(repo.require(any())).thenReturn(prev);
        when(planRepo.require(PLAN_ID)).thenReturn(planPo());
        when(initializer.init(PLAN_ID)).thenReturn(pipelinePo());
        var stub = PipelineStub.of(PIPELINE_ID);
        when(lifecycle.trigger(any())).thenReturn(IResponse.ok(stub));

        var response = trigger.rerun(PipelineStub.of(PIPELINE_ID));

        assertFalse(response.isFailed());
        verify(planRepo).require(PLAN_ID);
        verify(activities).publishAfterCommit(any());
    }
}
