/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.listeners;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.service.PipelineTerminalActivity;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ProjectActivityCdcListenerTest {

    private static final PipelineStub STUB = PipelineStub.of(11);
    private static final Instant CREATED_AT = Instant.parse("2026-01-02T03:00:00Z");
    private static final Instant COMPLETED_AT = Instant.parse("2026-01-02T03:05:00Z");

    @Mock
    private PipelineTerminalActivity terminalActivity;

    @InjectMocks
    private ProjectActivityCdcListener listener;

    private static PipelineState state(PipelineStatus status, @Nullable Instant completedAt) {
        return PipelineState.builder()
                .status(status)
                .stageCount(1)
                .initiatedAt(CREATED_AT)
                .completedAt(completedAt)
                .build();
    }

    private static PipelineStateChangedEvent event(PipelineStatus status) {
        return PipelineStateChangedEvent.of(STUB, state(status, COMPLETED_AT), null, 1L);
    }

    @Test
    void forwardsTerminalStatusToActivityPublisher() {
        listener.publish(event(PipelineStatus.CANCELED), PipelineStatus.CANCELED, COMPLETED_AT);

        verify(terminalActivity).publish(STUB, PipelineStatus.CANCELED, COMPLETED_AT);
    }

    @Test
    void on_emptyBody_dropped() {
        assertDoesNotThrow(() -> listener.on(new Message(new byte[0])));
        verify(terminalActivity, never()).publish(any(PipelineStub.class), any(), any());
    }

    @Test
    void skipsNonTerminalStatus() {
        listener.publish(event(PipelineStatus.RUNNING), PipelineStatus.RUNNING, null);

        verify(terminalActivity, never()).publish(any(PipelineStub.class), any(), any());
    }
}
