/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.listeners;

import org.febit.common.rabbit.delay.DelayQueuePublishException;
import org.febit.common.rabbit.delay.RabbitDelayQueue;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.workflow.component.GuardMetrics;
import org.febit.libci.platform.workflow.config.guard.GuardDelayProps;
import org.febit.libci.platform.workflow.config.guard.GuardReconcileProps;
import org.febit.libci.platform.workflow.config.rabbit.DelayConfig;
import org.febit.libci.platform.workflow.contract.cdc.event.JobHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateRemovedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.RunnerHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.StageStateChangedEvent;
import org.febit.libci.platform.workflow.guard.GuardConst;
import org.febit.libci.platform.workflow.guard.JobStuckSnapshot;
import org.febit.libci.platform.workflow.guard.PipelineStuckSnapshot;
import org.febit.libci.platform.workflow.guard.RunnerStuckSnapshot;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.support.CdcMessages;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class GuardCdcListener {

    private final GuardReconcileProps reconcileProps;
    private final GuardDelayProps delayProps;
    private final GuardMetrics metrics;
    @Qualifier(DelayConfig.DELAY_QUEUE_BEAN_NAME)
    private final RabbitDelayQueue delayQueue;
    private final JobStore jobStore;

    @RabbitListener(
            queues = "#{cdcGuardQueueNaming.queue()}",
            containerFactory = "cdcGuardListenerContainerFactory"
    )
    public void on(Message message) {
        switch (CdcMessages.decode(message)) {
            case PipelineStateChangedEvent e -> armPipeline(e);
            case JobStateChangedEvent e -> armJob(e);
            case JobHeartbeatLostEvent e -> armJobHeartbeat(e);
            case RunnerHeartbeatLostEvent e -> armRunnerHeartbeat(e);
            case StageStateChangedEvent _ -> {
                // stage state changed, no need to guard
            }
            case JobStateRemovedEvent _ -> {
                // job state removed, no need to guard
            }
            case null -> {
            }
        }
    }

    public void armPipeline(PipelineStateChangedEvent event) {
        var snapshot = PipelineStuckSnapshot.of(event);
        var status = snapshot.status();

        var stuckDelay = delayForPipelineStuck(status);
        if (stuckDelay != null) {
            offerGuard(GuardConst.RoutingKeys.STUCK_PIPELINE, snapshot.jsonify(), stuckDelay, snapshot);
        }

        if (status.isTerminal()) {
            offerGuard(GuardConst.RoutingKeys.CLEANUP, snapshot.jsonify(), delayProps.cleanupHoldFor(status), snapshot);
        }

        var orphanDelay = delayForPipelineOrphan(status);
        if (orphanDelay != null) {
            offerGuard(GuardConst.RoutingKeys.ORPHAN, snapshot.jsonify(), orphanDelay, snapshot);
        }
    }

    private void offerGuard(String routingKey, String json, Duration delay, Object context) {
        try {
            delayQueue.offer(routingKey, json, delay);
            log.trace("[Guard] Armed: routingKey={} delay={} context={}", routingKey, delay, context);
        } catch (DelayQueuePublishException e) {
            log.error("[Guard] Failed to arm: routingKey={} context={}", routingKey, context, e);
            metrics.delay().error();
            throw e;
        }
    }

    public void armJob(JobStateChangedEvent event) {
        var snapshot = JobStuckSnapshot.of(event);
        var status = snapshot.status();
        if (status == JobAttemptStatus.DELAYED) {
            armDelayedJob(event, snapshot);
            return;
        }
        var delay = delayForJobStuck(status);
        if (delay == null) {
            return;
        }
        offerGuard(GuardConst.RoutingKeys.STUCK_JOB, snapshot.jsonify(), delay, snapshot);
    }

    private void armDelayedJob(JobStateChangedEvent event, JobStuckSnapshot snapshot) {
        var delayedUntil = event.state().delayedUntil();
        if (delayedUntil == null) {
            log.warn("[Guard] Delayed job state missing delayedUntil, no guard armed stub={}", event.job());
            return;
        }
        var delay = Duration.between(Instant.now(), delayedUntil);
        if (delay.isNegative()) {
            delay = delayProps.delayedJobStuckDelay();
        } else {
            delay = delay.plus(delayProps.delayedJobStuckDelay());
        }
        offerGuard(GuardConst.RoutingKeys.STUCK_DELAYED_JOB, snapshot.jsonify(), delay, delayedUntil);
    }

    public void armJobHeartbeat(JobHeartbeatLostEvent event) {
        var state = jobStore.find(event.job());
        if (state == null || state.status() != JobAttemptStatus.RUNNING) {
            return;
        }
        offerJobStuck(state, delayProps.jobHeartbeatDelay());
    }

    public void armRunnerHeartbeat(RunnerHeartbeatLostEvent event) {
        offerGuard(
                GuardConst.RoutingKeys.STUCK_RUNNER,
                RunnerStuckSnapshot.of(event.runner()).jsonify(),
                delayProps.runnerHeartbeatDelay(),
                event.runner()
        );
    }

    private void offerJobStuck(JobStateRecord state, Duration delay) {
        offerGuard(GuardConst.RoutingKeys.STUCK_JOB, JobStuckSnapshot.of(state).jsonify(), delay, state.key());
    }

    @Nullable
    private Duration delayForPipelineStuck(PipelineStatus status) {
        return switch (status) {
            case CREATED -> reconcileProps.createdMaxAge();
            case RETRY_RESETTING -> reconcileProps.retryResettingMaxAge();
            case RUNNING,
                 CANCELING -> delayProps.stuckRunningDelay();
            case SUCCESS, FAILED, CANCELED -> null;
        };
    }

    @Nullable
    private Duration delayForJobStuck(JobAttemptStatus status) {
        return switch (status) {
            case RUNNING -> delayProps.jobRunningDelay();
            case CANCELING -> delayProps.jobCancelingDelay();
            case SCHEDULED,
                 PENDING,
                 PREPARING -> delayProps.jobScheduleDelay();
            case DELAYED -> null;
            case CREATED, MANUAL, SKIPPED, CANCELED, FAILED, SUCCESS -> null;
        };
    }

    @Nullable
    private Duration delayForPipelineOrphan(PipelineStatus status) {
        return switch (status) {
            case CREATED, RUNNING, CANCELING -> delayProps.orphanMaxAge();
            case RETRY_RESETTING, SUCCESS, FAILED, CANCELED -> null;
        };
    }

}
