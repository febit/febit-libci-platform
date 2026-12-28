/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.listeners;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.workflow.config.rabbit.DelayedJobRabbitConfig;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.lifecycle.Lifecycle;
import org.febit.libci.platform.workflow.support.MessageBodies;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class DelayedJobListener {

    private final Lifecycle<PipelineState, StageState, JobState> lifecycle;

    @RabbitListener(
            queues = DelayedJobRabbitConfig.QUEUE_SPEL,
            containerFactory = "delayedJobListenerContainerFactory"
    )
    public void on(Message message) {
        var stub = MessageBodies.decode(message, JobAttemptStub.class);
        if (stub == null) {
            throw new IllegalStateException(
                    "Undecodable delayed job message routingKey="
                            + message.getMessageProperties().getReceivedRoutingKey()
                            + " bodyLength=" + message.getBody().length
            );
        }
        var result = lifecycle.job().promoteDelayed(stub);
        if (!result.isOk()) {
            log.warn("[Workflow] Failed to promote delayed job, discarding: {}", result);
        }
    }
}
