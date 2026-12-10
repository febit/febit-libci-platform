/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;

import lombok.experimental.Accessors;

import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;

@lombok.Getter
@Component
@Accessors(fluent = true)
public class LifecycleMetrics {

    private final Pipelines pipelines;
    private final Jobs jobs;
    private final Stages stages;

    public LifecycleMetrics(MeterRegistry registry) {
        this.pipelines = new Pipelines(registry);
        this.jobs = new Jobs(registry);
        this.stages = new Stages(registry);
    }

    public static class Pipelines {
        private final Counter created;
        private final Counter started;
        private final Counter success;
        private final Counter failed;
        private final Counter canceled;
        private final Counter initFailed;
        private final Counter retried;
        private final Map<PipelineStatus, Timer> duration;

        Pipelines(MeterRegistry r) {
            this.created = Counter.builder("lifecycle.pipeline.created")
                    .description("Pipeline created in Etcd")
                    .register(r);
            this.started = Counter.builder("lifecycle.pipeline.started")
                    .description("Pipeline started (CREATED->RUNNING)")
                    .register(r);
            this.success = Counter.builder("lifecycle.pipeline.success")
                    .description("Pipeline completed successfully")
                    .register(r);
            this.failed = Counter.builder("lifecycle.pipeline.failed")
                    .description("Pipeline failed")
                    .register(r);
            this.canceled = Counter.builder("lifecycle.pipeline.canceled")
                    .description("Pipeline canceled")
                    .register(r);
            this.initFailed = Counter.builder("lifecycle.pipeline.init.failed")
                    .description("Pipeline job initialization failures")
                    .register(r);
            this.retried = Counter.builder("lifecycle.pipeline.retry")
                    .description("Pipeline retries (manual)")
                    .register(r);
            var duration = new EnumMap<PipelineStatus, Timer>(PipelineStatus.class);
            for (var outcome : PipelineStatus.values()) {
                if (!outcome.isTerminal()) {
                    continue;
                }
                duration.put(outcome, Timer.builder("lifecycle.pipeline.time")
                        .tag("outcome", outcome.getValue())
                        .description("Pipeline total duration (created -> terminal) by outcome")
                        .register(r)
                );
            }
            this.duration = duration;
        }

        public void created() {
            created.increment();
        }

        public void started() {
            started.increment();
        }

        public void success() {
            success.increment();
        }

        public void failed() {
            failed.increment();
        }

        public void canceled() {
            canceled.increment();
        }

        public void initFailed() {
            initFailed.increment();
        }

        public void retried() {
            retried.increment();
        }

        public void time(PipelineStatus outcome, Duration d) {
            duration.get(outcome).record(d);
        }
    }

    public static class Jobs {
        private final Counter dispatched;
        private final Counter claimed;
        private final Counter success;
        private final Counter failed;
        private final Counter canceled;
        private final Counter skipped;
        private final Counter manualRetried;
        private final Counter autoRetried;
        private final Timer dispatchTime;
        private final Timer executionTime;
        private final Timer queueTime;
        private final Timer manualWait;
        private final Counter retryExhausted;
        private final Counter canceledManual;
        private final Counter canceledCascade;

        Jobs(MeterRegistry r) {
            this.dispatched = Counter.builder("lifecycle.job.dispatched")
                    .description("Jobs dispatched to SCHEDULED")
                    .register(r);
            this.claimed = Counter.builder("lifecycle.job.claimed")
                    .description("Jobs claimed by runners (SCHEDULED->RUNNING)")
                    .register(r);
            this.success = Counter.builder("lifecycle.job.success")
                    .description("Jobs completed successfully")
                    .register(r);
            this.failed = Counter.builder("lifecycle.job.failed")
                    .description("Jobs failed")
                    .register(r);
            this.canceled = Counter.builder("lifecycle.job.canceled")
                    .description("Jobs canceled (manual + pipeline cancel)")
                    .register(r);
            this.skipped = Counter.builder("lifecycle.job.skipped")
                    .description("Jobs skipped (cascade or stage fail)")
                    .register(r);
            this.manualRetried = Counter.builder("lifecycle.job.retry.manual")
                    .description("Job retries (manual)")
                    .register(r);
            this.autoRetried = Counter.builder("lifecycle.job.retry.auto")
                    .description("Job auto-recovery (skipped -> created)")
                    .register(r);
            this.dispatchTime = Timer.builder("lifecycle.job.dispatch.time")
                    .description("Job dispatch latency (created -> scheduled)")
                    .register(r);
            this.executionTime = Timer.builder("lifecycle.job.execution.time")
                    .description("Job execution duration (started -> terminal)")
                    .register(r);
            this.queueTime = Timer.builder("lifecycle.job.queue.time")
                    .description("Job queue wait (scheduled -> started)")
                    .register(r);
            this.manualWait = Timer.builder("lifecycle.job.manual.time")
                    .description("Job wait for manual confirmation (created -> manualConfirmedAt)")
                    .register(r);
            this.retryExhausted = Counter.builder("lifecycle.job.retry.exhausted")
                    .description("Job failures after exhausting retries")
                    .register(r);
            this.canceledManual = Counter.builder("lifecycle.job.canceled.manual")
                    .description("Jobs canceled manually (direct cancel)")
                    .register(r);
            this.canceledCascade = Counter.builder("lifecycle.job.canceled.cascade")
                    .description("Jobs canceled by pipeline-level cascade")
                    .register(r);
        }

        public void dispatched(int count) {
            dispatched.increment(count);
        }

        public void claimed() {
            claimed.increment();
        }

        public void success() {
            success.increment();
        }

        public void failed() {
            failed.increment();
        }

        public void canceled(int count) {
            canceled.increment(count);
        }

        public void skipped(int count) {
            skipped.increment(count);
        }

        public void manualRetried(int count) {
            manualRetried.increment(count);
        }

        public void autoRetried(int count) {
            autoRetried.increment(count);
        }

        public void dispatchTime(Duration d) {
            dispatchTime.record(d);
        }

        public void executionTime(Duration d) {
            executionTime.record(d);
        }

        public void queueTime(Duration d) {
            queueTime.record(d);
        }

        public void manualWait(Duration d) {
            manualWait.record(d);
        }

        public void retryExhausted(int count) {
            retryExhausted.increment(count);
        }

        public void canceledManual(int count) {
            canceledManual.increment(count);
        }

        public void canceledCascade(int count) {
            canceledCascade.increment(count);
        }
    }

    public static class Stages {
        private final Counter activated;
        private final Counter completed;
        private final Counter skipped;

        Stages(MeterRegistry r) {
            this.activated = Counter.builder("lifecycle.stage.activated")
                    .description("Stages activated (WAITING->RUNNING)")
                    .register(r);
            this.completed = Counter.builder("lifecycle.stage.completed")
                    .description("Stages completed (terminal)")
                    .register(r);
            this.skipped = Counter.builder("lifecycle.stage.skipped")
                    .description("Stages skipped due to previous stage failure")
                    .register(r);
        }

        public void activated() {
            activated.increment();
        }

        public void completed() {
            completed.increment();
        }

        public void skipped() {
            skipped.increment();
        }
    }
}
