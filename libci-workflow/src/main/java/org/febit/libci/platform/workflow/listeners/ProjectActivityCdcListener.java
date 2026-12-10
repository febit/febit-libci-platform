/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.listeners;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.service.PipelineTerminalActivity;
import org.febit.libci.platform.workflow.support.CdcMessages;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@Component
@lombok.RequiredArgsConstructor
public class ProjectActivityCdcListener {

    private final PipelineTerminalActivity terminalActivity;

    @RabbitListener(queues = "#{cdcActivityQueueNaming.queue()}")
    @Transactional(rollbackFor = Exception.class)
    public void on(Message message) {
        var event = CdcMessages.decode(message);
        if (event == null) {
            return;
        }
        if (!(event instanceof PipelineStateChangedEvent e)) {
            return;
        }
        var state = e.state();
        if (state == null) {
            return;
        }
        publish(e, state.status(), state.completedAt());
    }

    void publish(PipelineStateChangedEvent event, PipelineStatus status, @Nullable Instant completedAt) {
        if (!status.isTerminal()) {
            return;
        }
        terminalActivity.publish(event.pipeline(), status, completedAt);
    }
}
