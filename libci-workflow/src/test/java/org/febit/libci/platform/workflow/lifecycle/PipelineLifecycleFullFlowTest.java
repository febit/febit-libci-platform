/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import io.etcd.jetcd.Client;
import io.etcd.jetcd.test.EtcdClusterExtension;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.JobAttrs;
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
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.repository.JobPlanRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.PipelineStore;
import org.febit.libci.platform.workflow.store.StageStore;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PipelineLifecycleFullFlowTest {

    @RegisterExtension
    static final EtcdClusterExtension cluster = EtcdClusterExtension.builder()
            .withClusterName("lifecycle-full")
            .withNodes(1)
            .withImage("quay.io/coreos/etcd:v3.5.14")
            .build();
    static final AtomicLong pidGen = new AtomicLong(2000);
    static LifecycleHarness harness;
    static PipelineLifecycle pipelineLifecycle;
    static JobLifecycle jobLifecycle;
    static PipelineStore pipelineStore;
    static StageStore stageStore;
    static JobStore jobStore;
    static LifecycleWatcher watcher;
    static PipelineRepo pipelineRepo;
    static JobPlanRepo jobPlanRepo;
    static JobAttemptRepo jobAttemptRepo;
    static JobPlanPO p1, p2, p3;
    static JobAttrs attrs;
    static PipelinePO pipelinePo;

    @BeforeAll
    static void wire() {
        var client = Client.builder().endpoints(cluster.clientEndpoints()).build();
        harness = LifecycleHarness.wire(client);
        pipelineLifecycle = harness.pipelineLifecycle;
        jobLifecycle = harness.jobLifecycle;
        pipelineStore = harness.pipelineStore;
        stageStore = harness.stageStore;
        jobStore = harness.jobStore;
        pipelineRepo = harness.pipelineRepo;
        jobPlanRepo = harness.jobPlanRepo;
        jobAttemptRepo = harness.jobAttemptRepo;
        watcher = new LifecycleWatcher(
                pipelineLifecycle, jobLifecycle, pipelineStore, stageStore, jobStore, harness.runner);

        attrs = new JobAttrs();
        attrs.setRetryMax(0);
        var jobSpec = mock(JobSpec.class);
        when(jobSpec.when()).thenReturn(JobSpec.When.ALWAYS);
        when(jobSpec.startIn()).thenReturn(null);

        var relation = new JobRelation(2, 1, false, false);

        p1 = new JobPlanPO();
        p1.setIid(1);
        p1.setAttrs(attrs);
        p1.setRelations(List.of(relation));
        p1.setSpec(jobSpec);

        p2 = new JobPlanPO();
        p2.setIid(2);
        p2.setAttrs(attrs);
        p2.setRelations(List.of(relation));
        p2.setSpec(jobSpec);

        p3 = new JobPlanPO();
        p3.setIid(3);
        p3.setAttrs(attrs);
        p3.setRelations(List.of());
        p3.setSpec(jobSpec);

        pipelinePo = new PipelinePO();
        pipelinePo.setStatus(PipelineStatus.CREATED);
        pipelinePo.setStageCount(2);
        pipelinePo.setCreatedAt(Instant.now());
    }

    @BeforeEach
    void resetStubs() {
        when(pipelineRepo.require(any())).thenReturn(pipelinePo);
        when(jobAttemptRepo.list(any())).thenReturn(List.of());
        when(jobPlanRepo.listByIds(any())).thenReturn(List.of(p1, p2, p3));
        when(jobPlanRepo.requireOptionsByJobId(anyLong())).thenReturn(attrs);
    }

    private static JobAttemptPO attempt(PipelineStub pipe, int jobIid, int stageIid, long jobId) {
        var po = new JobAttemptPO();
        po.setPipelineId(pipe.pipelineId());
        po.setJobIid(jobIid);
        po.setStageIid(stageIid);
        po.setAttempt(1);
        po.setJobId(jobId);
        po.setStatus(JobAttemptStatus.CREATED);
        po.setCreatedAt(Instant.now());
        po.setJobPlanId((long) jobIid);
        return po;
    }

    private static PipelineStub newPipeline() {
        return PipelineStub.of(pidGen.incrementAndGet());
    }

    private static void bindPipeline(PipelineStub pipe) {
        var attempts = List.of(
                attempt(pipe, 1, 1, 1_001L),
                attempt(pipe, 2, 1, 1_002L),
                attempt(pipe, 3, 2, 1_003L)
        );
        when(jobAttemptRepo.list(any())).thenReturn(attempts);
    }

    @Test
    void fullLifecycle_succeedsWithInStageDependency() {
        var pipe = newPipeline();
        bindPipeline(pipe);
        var stage1 = StageStub.of(pipe, 1);
        var stage2 = StageStub.of(pipe, 2);
        var job1 = JobStub.of(pipe.pipelineId(), 1, 1);
        var job2 = JobStub.of(pipe.pipelineId(), 1, 2);
        var job3 = JobStub.of(pipe.pipelineId(), 2, 3);

        assertTrue(pipelineLifecycle.trigger(pipe).isSuccess());

        assertEquals(PipelineStatus.RUNNING, pipelineStore.find(pipe).value().status());
        assertEquals(StageStatus.RUNNING, stageStore.find(stage1).value().status());
        assertEquals(JobAttemptStatus.SCHEDULED, jobStore.find(JobAttemptStub.of(job1, 1)).status());
        assertEquals(JobAttemptStatus.CREATED, jobStore.find(JobAttemptStub.of(job2, 1)).status());

        watcher.runToCompletion(pipe, 12);

        assertEquals(PipelineStatus.SUCCESS, pipelineStore.find(pipe).value().status());
        assertEquals(StageStatus.SUCCESS, stageStore.find(stage1).value().status());
        assertEquals(StageStatus.SUCCESS, stageStore.find(stage2).value().status());
        assertEquals(JobAttemptStatus.SUCCESS, jobStore.find(JobAttemptStub.of(job1, 1)).status());
        assertEquals(JobAttemptStatus.SUCCESS, jobStore.find(JobAttemptStub.of(job2, 1)).status());
        assertEquals(JobAttemptStatus.SUCCESS, jobStore.find(JobAttemptStub.of(job3, 1)).status());
    }

    @Test
    void fullLifecycle_failsWhenJobFails_propagationToPipeline() {
        var pipe = newPipeline();
        bindPipeline(pipe);
        var stage1 = StageStub.of(pipe, 1);
        var stage2 = StageStub.of(pipe, 2);
        var job1 = JobStub.of(pipe.pipelineId(), 1, 1);
        var job2 = JobStub.of(pipe.pipelineId(), 1, 2);
        var job3 = JobStub.of(pipe.pipelineId(), 2, 3);

        assertTrue(pipelineLifecycle.trigger(pipe).isSuccess());

        watcher.runToCompletion(pipe, 12, Set.of(job2));

        assertEquals(PipelineStatus.FAILED, pipelineStore.find(pipe).value().status());
        assertEquals(StageStatus.FAILED, stageStore.find(stage1).value().status());
        assertEquals(StageStatus.FAILED, stageStore.find(stage2).value().status());
        assertEquals(JobAttemptStatus.SUCCESS, jobStore.find(JobAttemptStub.of(job1, 1)).status());
        assertEquals(JobAttemptStatus.FAILED, jobStore.find(JobAttemptStub.of(job2, 1)).status());
        assertEquals(JobAttemptStatus.SUCCESS, jobStore.find(JobAttemptStub.of(job3, 1)).status());
    }

    @Test
    void fullLifecycle_retriesFailedJobThenSucceeds() {
        var attrsRetry = new JobAttrs();
        attrsRetry.setRetryMax(1);
        when(jobPlanRepo.requireOptionsByJobId(eq(1_003L))).thenReturn(attrsRetry);

        var pipe = newPipeline();
        bindPipeline(pipe);
        var stage1 = StageStub.of(pipe, 1);
        var stage2 = StageStub.of(pipe, 2);
        var job1 = JobStub.of(pipe.pipelineId(), 1, 1);
        var job2 = JobStub.of(pipe.pipelineId(), 1, 2);
        var job3 = JobStub.of(pipe.pipelineId(), 2, 3);

        assertTrue(pipelineLifecycle.trigger(pipe).isSuccess());

        watcher.runToCompletion(pipe, 12, Set.of(job3));

        assertEquals(PipelineStatus.SUCCESS, pipelineStore.find(pipe).value().status());
        assertEquals(StageStatus.SUCCESS, stageStore.find(stage1).value().status());
        assertEquals(StageStatus.SUCCESS, stageStore.find(stage2).value().status());
        assertEquals(JobAttemptStatus.SUCCESS, jobStore.find(JobAttemptStub.of(job1, 1)).status());
        assertEquals(JobAttemptStatus.SUCCESS, jobStore.find(JobAttemptStub.of(job2, 1)).status());
        var job3State = jobStore.find(job3);
        assertNotNull(job3State);
        assertEquals(JobAttemptStatus.SUCCESS, job3State.status());
        assertEquals(2, job3State.value().attempt());
    }

    @Test
    void fullLifecycle_cancelMidFlight_marksCanceling() {
        var pipe = newPipeline();
        bindPipeline(pipe);
        var stage1 = StageStub.of(pipe, 1);
        var job1 = JobStub.of(pipe.pipelineId(), 1, 1);
        var job2 = JobStub.of(pipe.pipelineId(), 1, 2);

        assertTrue(pipelineLifecycle.trigger(pipe).isSuccess());

        watcher.dispatchCurrentStage(pipe);
        watcher.completeScheduledJobs(pipe, Set.of());
        assertEquals(JobAttemptStatus.CREATED, jobStore.find(JobAttemptStub.of(job2, 1)).status());
        assertEquals(StageStatus.RUNNING, stageStore.find(stage1).value().status());

        assertTrue(pipelineLifecycle.cancel(pipe).isSuccess());
        assertEquals(PipelineStatus.CANCELING, pipelineStore.find(pipe).value().status());
        assertEquals(StageStatus.CANCELING, stageStore.find(stage1).value().status());
        assertEquals(JobAttemptStatus.SUCCESS, jobStore.find(JobAttemptStub.of(job1, 1)).status());
        assertEquals(JobAttemptStatus.CANCELED, jobStore.find(JobAttemptStub.of(job2, 1)).status());
    }

    static class LifecycleWatcher {
        private final PipelineLifecycle pipelineLifecycle;
        private final JobLifecycle jobLifecycle;
        private final PipelineStore pipelineStore;
        private final StageStore stageStore;
        private final JobStore jobStore;
        private final RunnerStub runner;

        LifecycleWatcher(PipelineLifecycle pipelineLifecycle, JobLifecycle jobLifecycle,
                         PipelineStore pipelineStore, StageStore stageStore, JobStore jobStore,
                         RunnerStub runner) {
            this.pipelineLifecycle = pipelineLifecycle;
            this.jobLifecycle = jobLifecycle;
            this.pipelineStore = pipelineStore;
            this.stageStore = stageStore;
            this.jobStore = jobStore;
            this.runner = runner;
        }

        void runToCompletion(PipelineStub pipe, int maxTicks) {
            runToCompletion(pipe, maxTicks, Set.of());
        }

        void runToCompletion(PipelineStub pipe, int maxTicks, Set<JobStub> failJobs) {
            for (int i = 0; i < maxTicks; i++) {
                var ps = pipelineStore.find(pipe);
                if (ps == null || ps.value().status().isTerminal()) {
                    return;
                }
                dispatchCurrentStage(pipe);
                completeScheduledJobs(pipe, failJobs);
                dispatchCurrentStage(pipe);
                pipelineLifecycle.advance(pipe);
            }
        }

        void dispatchCurrentStage(PipelineStub pipe) {
            var ps = pipelineStore.find(pipe);
            if (ps == null) {
                return;
            }
            var status = ps.value().status();
            if (status != PipelineStatus.RUNNING && status != PipelineStatus.CANCELING) {
                return;
            }
            var stage = ps.currentStage();
            var ss = stageStore.find(stage);
            if (ss == null || ss.value().status() != StageStatus.RUNNING) {
                return;
            }
            jobLifecycle.dispatchInStage(stage, ss.value().fate(), jobStore.listIn(stage));
        }

        void completeScheduledJobs(PipelineStub pipe, Set<JobStub> failJobs) {
            for (var job : jobStore.listIn(pipe)) {
                if (job.value().status() != JobAttemptStatus.SCHEDULED) {
                    continue;
                }
                var attempt = job.attempt();
                jobLifecycle.claim(attempt, runner);
                var firstAttempt = job.value().attempt() == 1;
                var failed = failJobs.contains(job.key()) && firstAttempt;
                jobLifecycle.complete(JobReport.builder()
                        .stub(attempt)
                        .status(failed ? JobAttemptStatus.FAILED : JobAttemptStatus.SUCCESS)
                        .completedAt(Instant.now())
                        .exitCode(failed ? 1 : 0)
                        .failureReason(failed ? "boom" : null)
                        .build());
            }
        }
    }
}
