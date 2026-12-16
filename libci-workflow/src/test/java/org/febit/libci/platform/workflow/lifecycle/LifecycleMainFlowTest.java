/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import io.etcd.jetcd.Client;
import io.etcd.jetcd.test.EtcdClusterExtension;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.workflow.contract.model.JobReport;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.repository.JobPlanRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.LifecycleStateStore;
import org.febit.libci.platform.workflow.store.PipelineStore;
import org.febit.libci.platform.workflow.store.StageStore;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LifecycleMainFlowTest {

    @RegisterExtension
    static final EtcdClusterExtension cluster = EtcdClusterExtension.builder()
            .withClusterName("lifecycle")
            .withNodes(1)
            .withImage("quay.io/coreos/etcd:v3.5.14")
            .build();
    static final AtomicLong pidGen = new AtomicLong(1000);
    static final RunnerStub runner = RunnerStub.of(1L);

    static LifecycleHarness harness;
    static PipelineLifecycle pipelineLifecycle;
    static JobLifecycle jobLifecycle;
    static LifecycleStateStore stateStore;
    static PipelineStore pipelineStore;
    static StageStore stageStore;
    static JobStore jobStore;
    static PipelineRepo pipelineRepo;
    static JobPlanRepo jobPlanRepo;
    static JobAttemptRepo jobAttemptRepo;

    @BeforeAll
    static void wire() {
        var client = Client.builder().endpoints(cluster.clientEndpoints()).build();
        harness = LifecycleHarness.wire(client);
        pipelineLifecycle = harness.pipelineLifecycle;
        jobLifecycle = harness.jobLifecycle;
        stateStore = harness.lifecycleStateStore;
        pipelineStore = harness.pipelineStore;
        stageStore = harness.stageStore;
        jobStore = harness.jobStore;
        pipelineRepo = harness.pipelineRepo;
        jobPlanRepo = harness.jobPlanRepo;
        jobAttemptRepo = harness.jobAttemptRepo;

        var attrs = new JobAttrs();
        attrs.setRetryMax(0);
        var jobSpec = mock(JobSpec.class);
        when(jobSpec.when()).thenReturn(JobSpec.When.ALWAYS);
        when(jobSpec.startIn()).thenReturn(null);
        var jobPlanPo = new JobPlanPO();
        jobPlanPo.setIid(1);
        jobPlanPo.setAttrs(attrs);
        jobPlanPo.setRelations(List.of());
        jobPlanPo.setSpec(jobSpec);

        var pipelinePo = new PipelinePO();
        pipelinePo.setStatus(PipelineStatus.CREATED);
        pipelinePo.setStageCount(1);

        when(pipelineRepo.require(any())).thenReturn(pipelinePo);
        when(jobPlanRepo.listByIds(any())).thenReturn(List.of(jobPlanPo));
        when(jobPlanRepo.requireOptionsByJobId(anyLong())).thenReturn(attrs);
    }

    private static PipelineStub newPipeline() {
        return PipelineStub.of(pidGen.incrementAndGet());
    }

    private static void stubAttemptFor(PipelineStub pipe) {
        var attemptPo = new JobAttemptPO();
        attemptPo.setPipelineId(pipe.pipelineId());
        attemptPo.setJobPlanId(1L);
        attemptPo.setJobIid(1);
        attemptPo.setStageIid(1);
        attemptPo.setAttempt(1);
        attemptPo.setJobId(9_001L);
        attemptPo.setStatus(JobAttemptStatus.CREATED);
        attemptPo.setCreatedAt(Instant.now());
        when(jobAttemptRepo.list(any())).thenReturn(List.of(attemptPo));
    }

    private static JobState newJobState(long pipelineId, int stageIid, int jobIid, JobAttemptStatus status) {
        return JobState.builder()
                .jobId(pipelineId * 100L + jobIid)
                .stageIid(stageIid)
                .jobIid(jobIid)
                .attempt(1)
                .status(status)
                .retryMax(0)
                .dependencies(List.of())
                .dependents(List.of())
                .when(RunWhen.ALWAYS)
                .initiatedAt(Instant.now())
                .build();
    }

    @Test
    void pipelineSucceedsWhenAllJobsSucceed() {
        var pipe = newPipeline();
        stubAttemptFor(pipe);
        var stage = StageStub.of(pipe, 1);
        var job = JobStub.of(pipe.pipelineId(), 1, 1);
        var attempt = JobAttemptStub.of(job, 1);

        assertTrue(harness.trigger(pipe).isSuccess());
        assertEquals(JobAttemptStatus.SCHEDULED, jobStore.find(attempt).status());

        jobLifecycle.claim(attempt, runner);
        assertEquals(JobAttemptStatus.RUNNING, jobStore.find(attempt).status());

        assertTrue(jobLifecycle.complete(JobReport.builder()
                .stub(attempt)
                .status(JobAttemptStatus.SUCCESS)
                .completedAt(Instant.now())
                .exitCode(0)
                .build()).isOk());
        assertEquals(JobAttemptStatus.SUCCESS, jobStore.find(attempt).status());

        assertTrue(pipelineLifecycle.advance(pipe).isOk());
        assertEquals(StageStatus.SUCCESS, stageStore.find(stage).status());
        assertEquals(PipelineStatus.RUNNING, pipelineStore.find(pipe).status());

        assertTrue(pipelineLifecycle.advance(pipe).isOk());
        assertEquals(PipelineStatus.SUCCESS, pipelineStore.find(pipe).status());
    }

    @Test
    void pipelineFailsWhenJobFails() {
        var pipe = newPipeline();
        stubAttemptFor(pipe);
        var stage = StageStub.of(pipe, 1);
        var job = JobStub.of(pipe.pipelineId(), 1, 1);
        var attempt = JobAttemptStub.of(job, 1);

        assertTrue(harness.trigger(pipe).isSuccess());
        assertEquals(JobAttemptStatus.SCHEDULED, jobStore.find(attempt).status());

        jobLifecycle.claim(attempt, runner);
        assertTrue(jobLifecycle.complete(JobReport.builder()
                .stub(attempt)
                .status(JobAttemptStatus.FAILED)
                .completedAt(Instant.now())
                .exitCode(1)
                .failureReason("boom")
                .build()).isOk());
        assertEquals(JobAttemptStatus.FAILED, jobStore.find(attempt).status());

        assertTrue(pipelineLifecycle.advance(pipe).isOk());
        assertEquals(StageStatus.FAILED, stageStore.find(stage).status());
        assertEquals(PipelineStatus.RUNNING, pipelineStore.find(pipe).status());

        assertTrue(pipelineLifecycle.advance(pipe).isOk());
        assertEquals(PipelineStatus.FAILED, pipelineStore.find(pipe).status());
    }

    @Test
    void cancelRunningPipelineMarksStagesAndJobsCanceling() {
        var pipe = newPipeline();
        var stage = StageStub.of(pipe, 1);
        var job = JobStub.of(pipe.pipelineId(), 1, 1);
        var attempt = JobAttemptStub.of(job, 1);

        stateStore.commit(stateStore.buildChange(pipe, PipelineState.builder()
                .status(PipelineStatus.RUNNING)
                .stageCount(1)
                .stageIid(1)
                .initiatedAt(Instant.now())
                .build(), 0));
        stateStore.commit(stateStore.buildChange(stage,
                StageState.ofWaiting().toBuilder().status(StageStatus.RUNNING).build(), 0));
        stateStore.commit(stateStore.buildChange(job,
                newJobState(pipe.pipelineId(), 1, 1, JobAttemptStatus.SCHEDULED), 0));

        assertTrue(pipelineLifecycle.cancel(pipe).isOk());
        assertEquals(PipelineStatus.CANCELING, pipelineStore.find(pipe).status());
        assertEquals(StageStatus.CANCELING, stageStore.find(stage).status());
        assertEquals(JobAttemptStatus.CANCELED, jobStore.find(attempt).status());
    }
}
