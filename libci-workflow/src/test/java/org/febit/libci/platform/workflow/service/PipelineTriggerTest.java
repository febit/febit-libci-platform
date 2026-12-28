/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.service;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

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
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.model.PipelineTriggerParams;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.lifecycle.Lifecycle;
import org.febit.libci.platform.workflow.lifecycle.PipelineLifecycle;
import org.febit.libci.platform.workflow.repository.PipelinePlanRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.support.LifecycleMetrics;
import org.febit.libci.platform.workflow.support.Vars;

import java.time.Instant;
import java.util.List;

import static org.febit.libci.engine.predefined.Predefined.CI_CONFIG_PATH;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PipelineTriggerTest {

    private static final Long REPO_ID = 9101L;
    private static final String CONFIG = "ci/main.yaml";
    private static final long PLAN_ID = 21L;
    private static final long PIPELINE_ID = 7L;

    @Mock
    private Activities activities;
    @Mock
    private PipelineInitializer initializer;
    @Mock
    private PipelineRepo repo;
    @Mock
    private PipelinePlanRepo planRepo;
    @Mock
    private Lifecycle<PipelineState, StageState, JobState> lifecycle;
    @Mock
    private PipelineLifecycle<PipelineState, StageState, JobState> pipelineLifecycle;
    @Spy
    private final LifecycleMetrics metrics = new LifecycleMetrics(new SimpleMeterRegistry());
    @Mock
    private PipelineVarsService varsService;
    @Mock
    private PipelineComposer pipelineComposer;

    private PipelineTrigger trigger;

    @BeforeEach
    void setUp() {
        lenient().when(lifecycle.pipeline()).thenReturn(pipelineLifecycle);
        trigger = new PipelineTrigger(
                activities, initializer, repo, planRepo, lifecycle, metrics,
                varsService, pipelineComposer);
        when(pipelineLifecycle.init(any())).thenReturn(LifecycleResult.ok());
        when(pipelineLifecycle.start(any())).thenReturn(LifecycleResult.ok());
    }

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
        po.setStageCount(1);
        po.setCreatedAt(Instant.EPOCH);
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
    void trigger_persistsPlanThenInitThenStartsPipeline() {
        arrangeAssemblers(completePlan());
        when(initializer.savePlan(any(), any())).thenReturn(new PipelineInitializer.SaveResult(planPo(), true));
        when(initializer.init(PLAN_ID)).thenReturn(pipelinePo());
        var stub = PipelineStub.of(PIPELINE_ID);

        var response = trigger.trigger(form());

        assertFalse(response.isFailed());
        assertEquals(stub, response.getData());
        verify(initializer).savePlan(any(), any());
        verify(initializer).init(PLAN_ID);
        var order = inOrder(pipelineLifecycle);
        order.verify(pipelineLifecycle).init(stub);
        order.verify(pipelineLifecycle).start(stub);
        verify(activities).publishAfterCommit(any());
    }

    @Test
    void trigger_propagatesInitFailureWithoutActivity() {
        arrangeAssemblers(completePlan());
        when(initializer.savePlan(any(), any())).thenReturn(new PipelineInitializer.SaveResult(planPo(), true));
        when(initializer.init(PLAN_ID)).thenReturn(pipelinePo());
        when(pipelineLifecycle.init(any())).thenReturn(LifecycleResult.failed(
                LifecycleErrors.LIFECYCLE_PIPELINE_ALREADY_INITIALIZED, "dup"));

        var response = trigger.trigger(form());

        assertTrue(response.isFailed());
        verify(pipelineLifecycle, never()).start(any());
        verify(activities, never()).publishAfterCommit(any());
    }

    @Test
    void trigger_propagatesStartFailureWithoutActivity() {
        arrangeAssemblers(completePlan());
        when(initializer.savePlan(any(), any())).thenReturn(new PipelineInitializer.SaveResult(planPo(), true));
        when(initializer.init(PLAN_ID)).thenReturn(pipelinePo());
        when(pipelineLifecycle.start(any())).thenReturn(LifecycleResult.failed(
                LifecycleErrors.LIFECYCLE_STAGE_CAS_FAILED, "boom"));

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
        verify(pipelineLifecycle, never()).init(any());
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
        verify(pipelineLifecycle, never()).init(any());
    }

    @Test
    void rerun_reusesExistingPlan() {
        var prev = pipelinePo();
        prev.setStatus(PipelineStatus.SUCCESS);
        when(repo.require(any())).thenReturn(prev);
        when(planRepo.require(PLAN_ID)).thenReturn(planPo());
        when(initializer.init(PLAN_ID)).thenReturn(pipelinePo());
        var stub = PipelineStub.of(PIPELINE_ID);

        var response = trigger.rerun(stub);

        assertFalse(response.isFailed());
        assertEquals(stub, response.getData());
        verify(planRepo).require(PLAN_ID);
        verify(pipelineLifecycle).init(stub);
        verify(activities).publishAfterCommit(any());
    }
}
