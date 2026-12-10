/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.guard;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.workflow.LifecycleErrors;
import org.febit.libci.platform.workflow.cleanup.PipelineCleanupService;
import org.febit.libci.platform.workflow.component.GuardMetrics;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.PipelineStore;

import lombok.extern.slf4j.Slf4j;

import java.util.function.Function;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class GuardListener {

    private final StuckRecoveryActions actions;

    private final JobStore jobStore;
    private final PipelineStore pipelineStore;

    private final PipelineCleanupService cleanupService;

    private final GuardMetrics metrics;

    @RabbitListener(queues = "${app.guard.rabbit.queue}")
    public void on(Message message) {
        var routingKey = message.getMessageProperties().getReceivedRoutingKey();
        switch (routingKey) {
            case GuardConst.RoutingKeys.STUCK_PIPELINE -> onPipeline(message);
            case GuardConst.RoutingKeys.STUCK_JOB -> onJob(message);
            case GuardConst.RoutingKeys.STUCK_DELAYED_JOB -> onDelayedJob(message);
            case GuardConst.RoutingKeys.STUCK_RUNNER -> onRunner(message);
            case GuardConst.RoutingKeys.CLEANUP -> onCleanup(message);
            case GuardConst.RoutingKeys.ORPHAN -> onOrphan(message);
            case null -> throw new IllegalStateException("Guard message without routing key");
            default -> {
                log.warn("[Guard] Unknown guard routing key={}, rejecting", routingKey);
                metrics.delay().unknown();
                throw new IllegalStateException("Unknown guard routing key: " + routingKey);
            }
        }
    }

    private void onPipeline(Message message) {
        var snapshot = parse(message, "pipeline stuck", PipelineStuckSnapshot::from);
        var state = pipelineStore.find(snapshot.pipeline());
        if (!snapshot.match(state)) {
            metrics.delay().noOp();
            log.debug("[Guard] Pipeline stuck guard message no-op: {}", snapshot);
            return;
        }
        var acted = switch (snapshot.status()) {
            case CREATED -> actions.failStaleCreated(state);
            case RETRY_RESETTING -> actions.failRetryResetting(state);
            case RUNNING, CANCELING -> {
                var result = actions.tryAdvance(snapshot.pipeline(), state);
                yield result.isSuccess()
                        || result.isFailedWithStatus(LifecycleErrors.LIFECYCLE_PIPELINE_NOT_FOUND.getStatus());
            }
            case SUCCESS, FAILED, CANCELED -> false;
        };
        if (acted) {
            metrics.delay().acted();
            log.info("[Guard] Pipeline stuck guard acted pipeline={} status={}", snapshot.pipeline(), snapshot.status());
        }
    }

    private void onJob(Message message) {
        var snapshot = parse(message, "job stuck", JobStuckSnapshot::from);
        var state = jobStore.find(snapshot.job());
        if (!snapshot.match(state)) {
            metrics.delay().noOp();
            log.debug("[Guard] Job stuck guard message no-op: {}", snapshot);
            return;
        }
        var acted = state.status() == JobAttemptStatus.CANCELING
                ? actions.completeStuckCanceling(state)
                : actions.failJob(state);
        if (acted) {
            metrics.delay().acted();
            log.info("[Guard] Job stuck guard acted job={}", snapshot.job());
        }
    }

    private void onDelayedJob(Message message) {
        var snapshot = parse(message, "delayed job stuck", JobStuckSnapshot::from);
        var state = jobStore.find(snapshot.job());
        if (!snapshot.match(state)) {
            metrics.delay().noOp();
            log.debug("[Guard] Delayed job stuck guard message no-op: {}", snapshot);
            return;
        }
        if (actions.promoteDelayed(state)) {
            metrics.delay().acted();
            log.info("[Guard] Delayed job promoted job={}", snapshot.job());
        } else {
            metrics.delay().noOp();
        }
    }

    private void onRunner(Message message) {
        var snapshot = parse(message, "runner stuck", RunnerStuckSnapshot::from);
        var runner = snapshot.runner();
        var recovery = actions.recoverStuckRunner(runner);
        if (recovery.heartbeatAlive()) {
            metrics.delay().noOp();
            log.debug("[Guard] Runner heartbeat alive, skip stuck guard runner={}", runner);
            return;
        }
        for (var job : recovery.acted()) {
            metrics.delay().acted();
            log.info("[Guard] Runner stuck guard acted runner={} job={}", runner, job);
        }
        for (int i = 0; i < recovery.conflicts(); i++) {
            metrics.delay().noOp();
        }
    }

    private void onCleanup(Message message) {
        var snapshot = parse(message, "cleanup hold", PipelineStuckSnapshot::from);
        var state = pipelineStore.find(snapshot.pipeline());
        if (!snapshot.match(state)) {
            metrics.delay().noOp();
            log.debug("[Guard] Cleanup hold guard message no-op (revived/cleaned): {}", snapshot);
            return;
        }
        cleanupService.cleanup(snapshot.pipeline(), state);
        metrics.delay().acted();
        log.info("[Guard] Cleanup hold acted pipeline={}", snapshot.pipeline());
    }

    private void onOrphan(Message message) {
        var snapshot = parse(message, "orphan", PipelineStuckSnapshot::from);
        if (actions.markOrphanFailed(snapshot.pipeline())) {
            metrics.delay().acted();
            log.info("[Guard] Orphan marked failed pipeline={}", snapshot.pipeline());
        } else {
            metrics.delay().noOp();
        }
    }

    private <S> S parse(Message message, String label, Function<Message, S> parser) {
        var snapshot = parser.apply(message);
        if (snapshot == null) {
            metrics.delay().malformed();
            throw new IllegalStateException("Undecodable guard message: " + label);
        }
        log.debug("[Guard] Received {} guard message: {}", label, snapshot);
        return snapshot;
    }
}
