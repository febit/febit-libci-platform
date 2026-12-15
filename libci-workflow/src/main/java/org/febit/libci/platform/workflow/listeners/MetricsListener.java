/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.listeners;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.annotation.VisibleForTesting;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.workflow.component.LifecycleMetrics;
import org.febit.libci.platform.workflow.contract.cdc.event.JobHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateRemovedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.RunnerHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.StageStateChangedEvent;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.support.CdcMessages;

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.function.Consumer;

@Component
@lombok.RequiredArgsConstructor
public class MetricsListener {

    private final LifecycleMetrics metrics;

    private static <E> void emit(Consumer<E> consumer, @Nullable E event) {
        if (event == null) {
            return;
        }
        consumer.accept(event);
    }

    @RabbitListener(queues = "#{cdcMetricsQueueNaming.queue()}")
    public void on(Message message) {
        switch (CdcMessages.decode(message)) {
            case PipelineStateChangedEvent e -> emit(this::handle, e);
            case StageStateChangedEvent e -> emit(this::handle, e);
            case JobStateChangedEvent e -> emit(this::handle, e);
            case JobHeartbeatLostEvent _, RunnerHeartbeatLostEvent _, JobStateRemovedEvent _ -> {
            }
            case null -> {
            }
        }
    }

    @VisibleForTesting
    void handle(PipelineStateChangedEvent event) {
        var prev = event.prev();
        var prevStatus = prev != null ? prev.status() : null;
        var state = event.state();
        var status = state.status();
        if (prevStatus == status) {
            return;
        }
        switch (status) {
            case CREATED -> metrics.pipelines().created();
            case RUNNING -> metrics.pipelines().started();
            case SUCCESS -> {
                metrics.pipelines().success();
                recordDuration(state);
            }
            case FAILED -> {
                metrics.pipelines().failed();
                recordDuration(state);
            }
            case CANCELED -> {
                metrics.pipelines().canceled();
                recordDuration(state);
            }
            case RETRY_RESETTING, CANCELING -> {
            }
        }
    }

    private void recordDuration(PipelineState state) {
        var completedAt = state.completedAt();
        if (completedAt != null) {
            metrics.pipelines().time(state.status(), Duration.between(state.initiatedAt(), completedAt));
        }
    }

    @VisibleForTesting
    void handle(StageStateChangedEvent event) {
        var prev = event.prev();
        if (prev == null) {
            return;
        }
        var prevStatus = prev.status();
        var status = event.state().status();
        if (prevStatus == status) {
            return;
        }
        switch (status) {
            case RUNNING -> metrics.stages().activated();
            case SUCCESS, FAILED, CANCELED -> metrics.stages().completed();
            case SKIPPED -> metrics.stages().skipped();
            case WAITING -> {
            }
        }
    }

    @VisibleForTesting
    void handle(JobStateChangedEvent event) {
        var prev = event.prev();
        var state = event.state();

        if (prev == null) {
            return;
        }

        var prevStatus = prev.status();
        if (prevStatus == state.status()) {
            return;
        }

        recordTransition(prevStatus, state);
        recordManualWait(prevStatus, state);
    }

    private void recordTransition(JobAttemptStatus prevStatus, JobState state) {
        switch (state.status()) {
            case SCHEDULED -> {
                if (prevStatus != JobAttemptStatus.CREATED) {
                    return;
                }
                metrics.jobs().dispatched(1);
                var scheduledAt = state.scheduledAt();
                if (scheduledAt != null) {
                    metrics.jobs().dispatchTime(Duration.between(state.initiatedAt(), scheduledAt));
                }
            }
            case RUNNING -> {
                if (prevStatus != JobAttemptStatus.SCHEDULED) {
                    return;
                }
                metrics.jobs().claimed();
                var scheduledAt = state.scheduledAt();
                var startedAt = state.startedAt();
                if (scheduledAt != null && startedAt != null) {
                    metrics.jobs().queueTime(Duration.between(scheduledAt, startedAt));
                }
            }
            case SUCCESS -> {
                metrics.jobs().success();
                recordExecutionTime(state);
            }
            case FAILED -> {
                metrics.jobs().failed();
                recordExecutionTime(state);
                if (state.attempt() > state.retryMax()) {
                    metrics.jobs().retryExhausted(1);
                }
            }
            case CANCELED -> {
                metrics.jobs().canceled(1);
                recordExecutionTime(state);
            }
            case SKIPPED -> {
                metrics.jobs().skipped(1);
                recordExecutionTime(state);
            }
            case CREATED, MANUAL, PENDING, PREPARING, DELAYED, CANCELING -> {
            }
        }
    }

    private void recordManualWait(JobAttemptStatus prevStatus, JobState state) {
        if (prevStatus != JobAttemptStatus.MANUAL || state.status() == JobAttemptStatus.MANUAL) {
            return;
        }
        var manualConfirmedAt = state.manualConfirmedAt();
        if (manualConfirmedAt != null) {
            metrics.jobs().manualWait(Duration.between(state.initiatedAt(), manualConfirmedAt));
        }
    }

    private void recordExecutionTime(JobState state) {
        var startedAt = state.startedAt();
        var completedAt = state.completedAt();
        if (startedAt != null && completedAt != null) {
            metrics.jobs().executionTime(Duration.between(startedAt, completedAt));
        }
    }
}
