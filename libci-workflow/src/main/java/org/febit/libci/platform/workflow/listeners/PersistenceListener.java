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
import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.workflow.contract.cdc.event.JobHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateRemovedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.RunnerHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.StageStateChangedEvent;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.repository.StageRepo;
import org.febit.libci.platform.workflow.support.CdcMessages;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class PersistenceListener {

    private final PipelineRepo pipelineRepo;
    private final StageRepo stageRepo;
    private final JobAttemptRepo attemptRepo;

    private static <E> void emit(Consumer<E> consumer, @Nullable E event) {
        if (event == null) {
            return;
        }
        consumer.accept(event);
    }

    @RabbitListener(queues = "#{cdcPersistenceQueueNaming.queue()}")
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
        var pipeline = event.pipeline();
        var state = event.state();
        var revision = event.revision();
        var patched = Auths.scope(Auths.SYSTEM,
                () -> pipelineRepo.patch(pipeline, state, revision)
        );
        if (Boolean.TRUE.equals(patched)) {
            log.info("[Persist] Pipeline state persisted status={} pipeline={}", state.status(), pipeline);
        } else {
            log.warn(
                    "[Persist] Pipeline state patch skipped: row missing or stale revision pipeline={} status={} revision={}",
                    pipeline, state.status(), revision
            );
        }
    }

    @VisibleForTesting
    void handle(StageStateChangedEvent event) {
        var stage = event.stage();
        var state = event.state();
        var revision = event.revision();
        var patched = Auths.scope(Auths.SYSTEM,
                () -> stageRepo.patch(stage, state, revision)
        );
        if (Boolean.TRUE.equals(patched)) {
            log.debug("[Persist] Stage state persisted status={} stage={}", state.status(), stage);
        } else {
            log.warn(
                    "[Persist] Stage state patch skipped: row missing or stale revision stage={} status={} revision={}",
                    stage, state.status(), revision
            );
        }
    }

    @VisibleForTesting
    void handle(JobStateChangedEvent event) {
        var job = event.job();
        var state = event.state();
        var revision = event.revision();

        var patched = Auths.scope(Auths.SYSTEM,
                () -> attemptRepo.patch(state, revision)
        );
        if (Boolean.TRUE.equals(patched)) {
            log.debug("[Persist] Job state persisted status={} job={}", state.status(), job);
        } else {
            log.warn(
                    "[Persist] Job state patch skipped: row missing or stale revision job={} status={} revision={}",
                    job, state.status(), revision
            );
        }
    }
}
