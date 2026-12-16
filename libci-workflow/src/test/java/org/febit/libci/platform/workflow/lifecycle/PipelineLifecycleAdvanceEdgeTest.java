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

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.LifecycleStateStore;
import org.febit.libci.platform.workflow.store.PipelineStore;
import org.febit.libci.platform.workflow.store.StageStore;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PipelineLifecycleAdvanceEdgeTest {

    @RegisterExtension
    static final EtcdClusterExtension cluster = EtcdClusterExtension.builder()
            .withClusterName("lifecycle-advance")
            .withNodes(1)
            .withImage("quay.io/coreos/etcd:v3.5.14")
            .build();
    static final AtomicLong pidGen = new AtomicLong(3000);
    static LifecycleHarness harness;
    static PipelineLifecycle pipelineLifecycle;
    static LifecycleStateStore stateStore;
    static PipelineStore pipelineStore;
    static StageStore stageStore;
    static JobStore jobStore;

    @BeforeAll
    static void wire() {
        var client = Client.builder().endpoints(cluster.clientEndpoints()).build();
        harness = LifecycleHarness.wire(client);
        pipelineLifecycle = harness.pipelineLifecycle;
        stateStore = harness.lifecycleStateStore;
        pipelineStore = harness.pipelineStore;
        stageStore = harness.stageStore;
        jobStore = harness.jobStore;
    }

    private static PipelineStub newPipeline() {
        return PipelineStub.of(pidGen.incrementAndGet());
    }

    private static StageStub stageOf(PipelineStub pipe, int stageIid) {
        return StageStub.of(pipe, stageIid);
    }

    private static JobStub jobOf(PipelineStub pipe, int stageIid, int jobIid) {
        return JobStub.of(pipe.pipelineId(), stageIid, jobIid);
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

    private static void seedPipeline(PipelineStub pipe, PipelineStatus status, int stageIid, int stageCount) {
        stateStore.commit(stateStore.buildChange(pipe, PipelineState.builder()
                .status(status)
                .stageIid(stageIid)
                .stageCount(stageCount)
                .initiatedAt(Instant.now())
                .build(), 0));
    }

    @Test
    void advance_onCreatedPipeline_isRejectedWithStateConflict() {
        var pipe = newPipeline();
        seedPipeline(pipe, PipelineStatus.CREATED, 1, 1);

        var r = pipelineLifecycle.advance(pipe);

        assertEquals(409, r.toResponse().getStatus());
        assertEquals(PipelineStatus.CREATED, pipelineStore.find(pipe).value().status());
    }

    @Test
    void advance_onTerminalPipeline_isNoOp() {
        var pipe = newPipeline();
        seedPipeline(pipe, PipelineStatus.SUCCESS, 1, 1);

        var r = pipelineLifecycle.advance(pipe);

        assertTrue(r.isOk());
        assertEquals(PipelineStatus.SUCCESS, pipelineStore.find(pipe).value().status());
    }

    @Test
    void advance_bootsAndCompletesEmptyStage_inTwoAdvances() {
        var pipe = newPipeline();
        seedPipeline(pipe, PipelineStatus.RUNNING, 1, 1);
        stateStore.commit(stateStore.buildChange(stageOf(pipe, 1), StageState.ofWaiting(), 0));

        assertTrue(pipelineLifecycle.advance(pipe).isOk());
        assertEquals(StageStatus.SUCCESS, stageStore.find(stageOf(pipe, 1)).value().status());
        assertEquals(PipelineStatus.RUNNING, pipelineStore.find(pipe).value().status());

        assertTrue(pipelineLifecycle.advance(pipe).isOk());
        assertEquals(PipelineStatus.SUCCESS, pipelineStore.find(pipe).value().status());
    }

    @Test
    void advance_doesNotCompleteStageWithInFlightJob() {
        var pipe = newPipeline();
        seedPipeline(pipe, PipelineStatus.RUNNING, 1, 1);
        stateStore.commit(stateStore.buildChange(stageOf(pipe, 1),
                StageState.ofWaiting().toBuilder().status(StageStatus.RUNNING).build(), 0));
        var job = jobOf(pipe, 1, 1);
        stateStore.commit(stateStore.buildChange(job,
                newJobState(pipe.pipelineId(), 1, 1, JobAttemptStatus.SCHEDULED), 0));

        assertTrue(pipelineLifecycle.advance(pipe).isOk());

        assertEquals(StageStatus.RUNNING, stageStore.find(stageOf(pipe, 1)).value().status());
        assertEquals(JobAttemptStatus.SCHEDULED, jobStore.find(job).status());
        assertEquals(PipelineStatus.RUNNING, pipelineStore.find(pipe).value().status());

        assertTrue(pipelineLifecycle.advance(pipe).isOk());
        assertEquals(PipelineStatus.RUNNING, pipelineStore.find(pipe).value().status());
    }

    @Test
    void advance_progressesThroughStages_incrementally() {
        var pipe = newPipeline();
        seedPipeline(pipe, PipelineStatus.RUNNING, 1, 2);
        stateStore.commit(stateStore.buildChange(stageOf(pipe, 1),
                StageState.ofWaiting().toBuilder().status(StageStatus.SUCCESS).build(), 0));
        stateStore.commit(stateStore.buildChange(stageOf(pipe, 2), StageState.ofWaiting(), 0));

        assertTrue(pipelineLifecycle.advance(pipe).isOk());
        assertEquals(2, pipelineStore.find(pipe).value().stageIid());
        assertEquals(StageStatus.SUCCESS, stageStore.find(stageOf(pipe, 2)).value().status());
        assertEquals(PipelineStatus.RUNNING, pipelineStore.find(pipe).value().status());

        assertTrue(pipelineLifecycle.advance(pipe).isOk());
        assertEquals(PipelineStatus.SUCCESS, pipelineStore.find(pipe).value().status());
    }

    @Test
    void advance_resolvesCancelingPipeline_toCanceled() {
        var pipe = newPipeline();
        seedPipeline(pipe, PipelineStatus.CANCELING, 1, 1);
        stateStore.commit(stateStore.buildChange(stageOf(pipe, 1),
                StageState.ofWaiting().toBuilder()
                        .status(StageStatus.CANCELING).fate(StageFate.CANCEL).build(), 0));
        var job = jobOf(pipe, 1, 1);
        stateStore.commit(stateStore.buildChange(job,
                newJobState(pipe.pipelineId(), 1, 1, JobAttemptStatus.CANCELED), 0));

        assertTrue(pipelineLifecycle.advance(pipe).isOk());
        assertEquals(StageStatus.CANCELED, stageStore.find(stageOf(pipe, 1)).value().status());
        assertEquals(PipelineStatus.CANCELING, pipelineStore.find(pipe).value().status());

        assertTrue(pipelineLifecycle.advance(pipe).isOk());
        assertEquals(PipelineStatus.CANCELED, pipelineStore.find(pipe).value().status());
    }
}
