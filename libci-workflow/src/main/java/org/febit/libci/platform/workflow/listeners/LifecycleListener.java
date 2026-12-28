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
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.cdc.event.JobHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateRemovedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.RunnerHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.StageStateChangedEvent;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.lifecycle.Lifecycle;
import org.febit.libci.platform.workflow.support.CdcMessages;
import org.febit.libci.platform.workflow.support.LifecycleSupport;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class LifecycleListener {

    private final Lifecycle<PipelineState, StageState, JobState> lifecycle;

    private final LifecycleSupport support;

    private static <E> void emit(Consumer<E> consumer, @Nullable E event) {
        if (event == null) {
            return;
        }
        consumer.accept(event);
    }

    @RabbitListener(queues = "#{cdcLifecycleQueueNaming.queue()}")
    public void on(Message message) {
        switch (CdcMessages.decode(message)) {
            case StageStateChangedEvent e -> emit(this::handle, e);
            case JobStateChangedEvent e -> emit(this::handle, e);
            case PipelineStateChangedEvent _ -> {
                // No need to handle pipeline state changed event
            }
            case JobHeartbeatLostEvent _ -> {
                // Skip job heartbeat lost event
            }
            case RunnerHeartbeatLostEvent _ -> {
                // Skip runner heartbeat lost event
            }
            case JobStateRemovedEvent _ -> {
                // Skip job state removed event
            }
            case null -> {
            }
        }
    }

    @VisibleForTesting
    void handle(StageStateChangedEvent event) {
        if (event.prev() == null) {
            log.debug("[Workflow] Pipeline advance skipped: stage created stage={}", event.stage());
            return;
        }
        if (!event.state().isTerminal()) {
            log.trace("[Workflow] Pipeline advance skipped: stage not terminal stage={} stageStatus={}",
                    event.stage(), event.state().status());
            return;
        }
        var stub = PipelineStub.of(event.stage());
        log.debug("[Workflow] Pipeline advance requested pipeline={} stage={} stageStatus={}",
                stub, event.stage(), event.state().status());
        support.debounce(stub, key -> lifecycle.pipeline().advance(key));
    }

    @VisibleForTesting
    void handle(JobStateChangedEvent event) {
        if (event.prev() == null) {
            log.debug("[Workflow] Stage advance skipped: job created job={}", event.job());
            return;
        }
        if (!event.state().isTerminal()) {
            log.trace("[Workflow] Stage advance skipped: job not terminal job={} jobStatus={}",
                    event.job(), event.state().status());
            return;
        }
        var stub = event.job().stage();
        log.debug("[Workflow] Stage advance requested stage={} job={} jobStatus={}",
                stub, event.job(), event.state().status());
        support.debounce(stub, key -> lifecycle.pipeline().advanceStage(key));
    }
}
