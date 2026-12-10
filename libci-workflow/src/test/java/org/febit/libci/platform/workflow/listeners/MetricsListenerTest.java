/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.listeners;

import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.cdc.CdcChange;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.component.LifecycleMetrics;
import org.febit.libci.platform.workflow.contract.CdcConst;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.StageStateChangedEvent;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.PipelineStore;
import org.febit.libci.platform.workflow.store.StageStore;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class MetricsListenerTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final LifecycleMetrics metrics = new LifecycleMetrics(registry);
    private final MetricsListener listener = new MetricsListener(metrics);

    private static PipelineState pipeline(PipelineStatus status, boolean withTimes) {
        var b = PipelineState.builder()
                .status(status).stageCount(1).stageIid(1)
                .initiatedAt(Instant.EPOCH);
        if (withTimes) {
            b.startedAt(Instant.EPOCH.plusSeconds(1)).completedAt(Instant.EPOCH.plusSeconds(2));
        }
        return b.build();
    }

    private static StageState stage(StageStatus status) {
        var b = StageState.builder().status(status).fate(StageFate.FINE).initiatedAt(Instant.EPOCH);
        if (status.isTerminal()) {
            b.startedAt(Instant.EPOCH.plusSeconds(1)).completedAt(Instant.EPOCH.plusSeconds(2));
        }
        return b.build();
    }

    private static JobState job(
            JobAttemptStatus status, int attempt, int retryMax,
            Instant scheduledAt, Instant startedAt, Instant completedAt, Instant manualConfirmedAt
    ) {
        return JobState.builder()
                .jobId(1L).stageIid(1).jobIid(1).attempt(attempt).status(status).retryMax(retryMax)
                .dependencies(List.of()).dependents(List.of())
                .when(RunWhen.ON_SUCCESS)
                .initiatedAt(Instant.EPOCH)
                .scheduledAt(scheduledAt).startedAt(startedAt)
                .completedAt(completedAt).manualConfirmedAt(manualConfirmedAt)
                .build();
    }

    private static Message cdcMessage(String rule, String key, String value, String prev, long rev) {
        var change = new CdcChange(rule, CdcChange.Kind.PUT, null, null, null, key, value, prev, null, rev, null, null);
        return new Message(JacksonUtils.toJsonString(change).getBytes(StandardCharsets.UTF_8));
    }

    private static Message cdcDelete(String rule, String key, String prev, long rev) {
        var change = new CdcChange(rule, CdcChange.Kind.DELETE, null, null, null, key, null, prev, null, rev, null, null);
        return new Message(JacksonUtils.toJsonString(change).getBytes(StandardCharsets.UTF_8));
    }

    private double c(String name) {
        var m = registry.find(name).counter();
        return m == null ? 0d : m.count();
    }

    private Timer pTimer(String outcome) {
        return registry.find("lifecycle.pipeline.time").tag("outcome", outcome).timer();
    }

    @Test
    void on_pipelineEvent_recordsMetric() {
        var stub = PipelineStub.of(1L);
        var state = pipeline(PipelineStatus.CREATED, false);
        var prev = pipeline(PipelineStatus.RUNNING, false);
        listener.on(cdcMessage(CdcConst.Rules.PIPELINES,
                PipelineStore.CODEC.key().encode(stub).toString(StandardCharsets.UTF_8),
                PipelineStore.CODEC.value().encode(state).toString(StandardCharsets.UTF_8),
                PipelineStore.CODEC.value().encode(prev).toString(StandardCharsets.UTF_8), 7L));
        assertEquals(1, c("lifecycle.pipeline.created"));
    }

    @Test
    void on_stageEvent_recordsMetric() {
        var stub = new StageStub(1L, 1);
        var state = stage(StageStatus.RUNNING);
        var prev = stage(StageStatus.WAITING);
        listener.on(cdcMessage(CdcConst.Rules.STAGES,
                StageStore.CODEC.key().encode(stub).toString(StandardCharsets.UTF_8),
                StageStore.CODEC.value().encode(state).toString(StandardCharsets.UTF_8),
                StageStore.CODEC.value().encode(prev).toString(StandardCharsets.UTF_8), 7L));
        assertEquals(1, c("lifecycle.stage.activated"));
    }

    @Test
    void on_jobEvent_recordsMetric() {
        var stub = JobStub.of(1L, 1, 1);
        var state = job(JobAttemptStatus.SUCCESS, 1, 0, null, Instant.EPOCH.plusSeconds(1), Instant.EPOCH.plusSeconds(2), null);
        var prev = job(JobAttemptStatus.RUNNING, 1, 0, null, Instant.EPOCH.plusSeconds(1), null, null);
        listener.on(cdcMessage(CdcConst.Rules.JOBS,
                JobStore.CODEC.key().encode(stub).toString(StandardCharsets.UTF_8),
                JobStore.CODEC.value().encode(state).toString(StandardCharsets.UTF_8),
                JobStore.CODEC.value().encode(prev).toString(StandardCharsets.UTF_8), 7L));
        assertEquals(1, c("lifecycle.job.success"));
    }

    @Test
    void on_emptyBody_dropped() {
        assertDoesNotThrow(() -> listener.on(new Message(new byte[0])));
        assertThat(c("lifecycle.pipeline.created")).isZero();
    }

    @Test
    void on_jobRemovedEvent_ignored() {
        var stub = JobStub.of(1L, 1, 1);
        var prev = job(JobAttemptStatus.SUCCESS, 1, 0, null,
                Instant.EPOCH.plusSeconds(1), Instant.EPOCH.plusSeconds(2), null);
        listener.on(cdcDelete(CdcConst.Rules.JOBS,
                JobStore.CODEC.key().encode(stub).toString(StandardCharsets.UTF_8),
                JobStore.CODEC.value().encode(prev).toString(StandardCharsets.UTF_8), 7L));
        assertThat(c("lifecycle.job.success")).isZero();
    }

    @Test
    void pipelineSuccess_completedAtNull_noDuration() {
        var state = pipeline(PipelineStatus.SUCCESS, false);
        listener.handle(PipelineStateChangedEvent.of(
                PipelineStub.of(1L), state, pipeline(PipelineStatus.RUNNING, false), 1L));
        assertEquals(1, c("lifecycle.pipeline.success"));
        assertThat(pTimer(PipelineStatus.SUCCESS.getValue()).count()).isZero();
    }

    @Test
    void pipelineCanceled_completedAtNull_noDuration() {
        var state = pipeline(PipelineStatus.CANCELED, false);
        listener.handle(PipelineStateChangedEvent.of(
                PipelineStub.of(1L), state, pipeline(PipelineStatus.RUNNING, false), 1L));
        assertEquals(1, c("lifecycle.pipeline.canceled"));
        assertThat(pTimer(PipelineStatus.CANCELED.getValue()).count()).isZero();
    }

    @Test
    void jobDispatch_scheduledAtNull_noDispatchTime() {
        var state = job(JobAttemptStatus.SCHEDULED, 1, 0, null, null, null, null);
        var prev = job(JobAttemptStatus.CREATED, 1, 0, null, null, null, null);
        listener.handle(JobStateChangedEvent.of(JobStub.of(1L, 1, 1), state, prev, 1L));
        assertEquals(1, c("lifecycle.job.dispatched"));
        assertThat(registry.find("lifecycle.job.dispatch.time").timer().count()).isZero();
    }

    @Test
    void jobClaimed_scheduledOrStartedAtNull_noQueueTime() {
        var state = job(JobAttemptStatus.RUNNING, 1, 0, null, null, null, null);
        var prev = job(JobAttemptStatus.SCHEDULED, 1, 0, null, null, null, null);
        listener.handle(JobStateChangedEvent.of(JobStub.of(1L, 1, 1), state, prev, 1L));
        assertEquals(1, c("lifecycle.job.claimed"));
        assertThat(registry.find("lifecycle.job.queue.time").timer().count()).isZero();
    }

    @Test
    void jobSuccess_startedOrCompletedAtNull_noExecutionTime() {
        var state = job(JobAttemptStatus.SUCCESS, 1, 0, null, null, null, null);
        var prev = job(JobAttemptStatus.RUNNING, 1, 0, null, null, null, null);
        listener.handle(JobStateChangedEvent.of(JobStub.of(1L, 1, 1), state, prev, 1L));
        assertEquals(1, c("lifecycle.job.success"));
        assertThat(registry.find("lifecycle.job.execution.time").timer().count()).isZero();
    }

    @Test
    void jobManualWait_manualConfirmedAtNull_noManualTime() {
        var state = job(JobAttemptStatus.SCHEDULED, 1, 0, null, null, null, null);
        var prev = job(JobAttemptStatus.MANUAL, 1, 0, null, null, null, null);
        listener.handle(JobStateChangedEvent.of(JobStub.of(1L, 1, 1), state, prev, 1L));
        assertThat(registry.find("lifecycle.job.manual.time").timer().count()).isZero();
    }

    @Nested
    class Pipeline {
        @Test
        void sameStatus_noMetric() {
            var state = pipeline(PipelineStatus.SUCCESS, true);
            listener.handle(PipelineStateChangedEvent.of(PipelineStub.of(1L), state, state, 1L));
            assertThat(c("lifecycle.pipeline.success")).isZero();
            assertThat(pTimer(PipelineStatus.SUCCESS.getValue()).count()).isZero();
        }

        @Test
        void created() {
            listener.handle(PipelineStateChangedEvent.of(
                    PipelineStub.of(1L), pipeline(PipelineStatus.CREATED, false), pipeline(PipelineStatus.RUNNING, false), 1L));
            assertEquals(1, c("lifecycle.pipeline.created"));
        }

        @Test
        void started() {
            listener.handle(PipelineStateChangedEvent.of(
                    PipelineStub.of(1L), pipeline(PipelineStatus.RUNNING, false), pipeline(PipelineStatus.CREATED, false), 1L));
            assertEquals(1, c("lifecycle.pipeline.started"));
        }

        @TableTest("""
                Scenario | status   | expectCounter
                success  | SUCCESS  | lifecycle.pipeline.success
                failed   | FAILED   | lifecycle.pipeline.failed
                canceled | CANCELED | lifecycle.pipeline.canceled
                """)
        void terminal_recordsDuration(PipelineStatus status, String expectCounter) {
            var state = pipeline(status, true);
            listener.handle(PipelineStateChangedEvent.of(
                    PipelineStub.of(1L), state, pipeline(PipelineStatus.RUNNING, true), 1L));

            assertThat(c(expectCounter)).as("status=%s", status).isEqualTo(1);
            assertThat(pTimer(status.getValue()).count()).as("status=%s", status).isEqualTo(1);
        }
    }

    @Nested
    class Stage {
        @Test
        void prevNull_noMetric() {
            listener.handle(StageStateChangedEvent.of(new StageStub(1L, 1), stage(StageStatus.SUCCESS), null, 1L));
            assertThat(c("lifecycle.stage.completed")).isZero();
        }

        @Test
        void sameStatus_noMetric() {
            var s = stage(StageStatus.RUNNING);
            listener.handle(StageStateChangedEvent.of(new StageStub(1L, 1), s, s, 1L));
            assertThat(c("lifecycle.stage.activated")).isZero();
        }

        @Test
        void activated() {
            listener.handle(StageStateChangedEvent.of(
                    new StageStub(1L, 1), stage(StageStatus.RUNNING), stage(StageStatus.WAITING), 1L));
            assertEquals(1, c("lifecycle.stage.activated"));
        }

        @Test
        void completed() {
            listener.handle(StageStateChangedEvent.of(
                    new StageStub(1L, 1), stage(StageStatus.SUCCESS), stage(StageStatus.RUNNING), 1L));
            assertEquals(1, c("lifecycle.stage.completed"));
        }

        @Test
        void skipped() {
            listener.handle(StageStateChangedEvent.of(
                    new StageStub(1L, 1), stage(StageStatus.SKIPPED), stage(StageStatus.RUNNING), 1L));
            assertEquals(1, c("lifecycle.stage.skipped"));
        }

        @Test
        void waiting_noMetric() {
            listener.handle(StageStateChangedEvent.of(
                    new StageStub(1L, 1), stage(StageStatus.WAITING), stage(StageStatus.RUNNING), 1L));
            assertThat(c("lifecycle.stage.activated")).isZero();
            assertThat(c("lifecycle.stage.completed")).isZero();
            assertThat(c("lifecycle.stage.skipped")).isZero();
        }
    }

    @Nested
    class Job {
        @Test
        void prevNull_noMetric() {
            var state = job(JobAttemptStatus.SUCCESS, 1, 0, null, Instant.EPOCH, Instant.EPOCH, null);
            listener.handle(JobStateChangedEvent.of(JobStub.of(1L, 1, 1), state, null, 1L));
            assertThat(c("lifecycle.job.success")).isZero();
        }

        @Test
        void sameStatus_noMetric() {
            var s = job(JobAttemptStatus.RUNNING, 1, 0, null, Instant.EPOCH, null, null);
            listener.handle(JobStateChangedEvent.of(JobStub.of(1L, 1, 1), s, s, 1L));
            assertThat(c("lifecycle.job.claimed")).isZero();
        }

        @Test
        void dispatched_withDispatchTime() {
            var state = job(JobAttemptStatus.SCHEDULED, 1, 0, Instant.EPOCH.plusSeconds(1), null, null, null);
            listener.handle(JobStateChangedEvent.of(
                    JobStub.of(1L, 1, 1), state, job(JobAttemptStatus.CREATED, 1, 0, null, null, null, null), 1L));
            assertEquals(1, c("lifecycle.job.dispatched"));
            assertNotNull(registry.find("lifecycle.job.dispatch.time").timer());
        }

        @Test
        void claimed_withQueueTime() {
            var state = job(JobAttemptStatus.RUNNING, 1, 0, Instant.EPOCH.plusSeconds(1), Instant.EPOCH.plusSeconds(2), null, null);
            listener.handle(JobStateChangedEvent.of(
                    JobStub.of(1L, 1, 1), state,
                    job(JobAttemptStatus.SCHEDULED, 1, 0, Instant.EPOCH.plusSeconds(1), null, null, null), 1L));
            assertEquals(1, c("lifecycle.job.claimed"));
            assertNotNull(registry.find("lifecycle.job.queue.time").timer());
        }

        @Test
        void success_withExecutionTime() {
            var state = job(JobAttemptStatus.SUCCESS, 1, 0, null, Instant.EPOCH.plusSeconds(1), Instant.EPOCH.plusSeconds(2), null);
            listener.handle(JobStateChangedEvent.of(
                    JobStub.of(1L, 1, 1), state,
                    job(JobAttemptStatus.RUNNING, 1, 0, null, Instant.EPOCH.plusSeconds(1), null, null), 1L));
            assertEquals(1, c("lifecycle.job.success"));
            assertNotNull(registry.find("lifecycle.job.execution.time").timer());
        }

        @Test
        void failed_retryExhausted_whenAttemptExceedsRetryMax() {
            var state = job(JobAttemptStatus.FAILED, 2, 1, null, Instant.EPOCH.plusSeconds(1), Instant.EPOCH.plusSeconds(2), null);
            listener.handle(JobStateChangedEvent.of(
                    JobStub.of(1L, 1, 1), state,
                    job(JobAttemptStatus.RUNNING, 2, 1, null, Instant.EPOCH.plusSeconds(1), null, null), 1L));
            assertEquals(1, c("lifecycle.job.failed"));
            assertEquals(1, c("lifecycle.job.retry.exhausted"));
        }

        @Test
        void failed_noRetryExhausted_withinLimit() {
            var state = job(JobAttemptStatus.FAILED, 1, 1, null, Instant.EPOCH.plusSeconds(1), Instant.EPOCH.plusSeconds(2), null);
            listener.handle(JobStateChangedEvent.of(
                    JobStub.of(1L, 1, 1), state,
                    job(JobAttemptStatus.RUNNING, 1, 1, null, Instant.EPOCH.plusSeconds(1), null, null), 1L));
            assertEquals(1, c("lifecycle.job.failed"));
            assertThat(c("lifecycle.job.retry.exhausted")).isZero();
        }

        @Test
        void canceled() {
            var state = job(JobAttemptStatus.CANCELED, 1, 0, null, Instant.EPOCH.plusSeconds(1), Instant.EPOCH.plusSeconds(2), null);
            listener.handle(JobStateChangedEvent.of(
                    JobStub.of(1L, 1, 1), state,
                    job(JobAttemptStatus.RUNNING, 1, 0, null, Instant.EPOCH.plusSeconds(1), null, null), 1L));
            assertEquals(1, c("lifecycle.job.canceled"));
        }

        @Test
        void skipped() {
            var state = job(JobAttemptStatus.SKIPPED, 1, 0, null, null, null, null);
            listener.handle(JobStateChangedEvent.of(
                    JobStub.of(1L, 1, 1), state,
                    job(JobAttemptStatus.RUNNING, 1, 0, null, null, null, null), 1L));
            assertEquals(1, c("lifecycle.job.skipped"));
        }

        @Test
        void manualWait_recordedOnLeavingManual() {
            var state = job(JobAttemptStatus.SCHEDULED, 1, 0, Instant.EPOCH.plusSeconds(1), null, null, Instant.EPOCH.plusSeconds(1));
            var prev = job(JobAttemptStatus.MANUAL, 1, 0, null, null, null, Instant.EPOCH.plusSeconds(1));
            listener.handle(JobStateChangedEvent.of(JobStub.of(1L, 1, 1), state, prev, 1L));
            assertNotNull(registry.find("lifecycle.job.manual.time").timer());
        }
    }
}
