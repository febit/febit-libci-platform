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
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.workflow.config.rabbit.DelayedJobRabbitConfig;
import org.febit.libci.platform.workflow.lifecycle.JobLifecycle;

import java.nio.charset.StandardCharsets;

import static org.febit.libci.platform.test.mock.GenericMocks.mockResponse;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DelayedJobListenerTest {

    @Mock
    private JobLifecycle jobLifecycle;

    @InjectMocks
    private DelayedJobListener listener;

    private static Message msg(String json) {
        return new Message(json.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void queueFollowsDeclaredNaming() throws NoSuchMethodException {
        var annotation = DelayedJobListener.class
                .getMethod("on", Message.class)
                .getAnnotation(RabbitListener.class);

        assertArrayEquals(new String[]{DelayedJobRabbitConfig.QUEUE_SPEL}, annotation.queues());
    }

    @TableTest("""
            Scenario   | payload
            empty body | ''
            not json   | not-a-json
            """)
    void unparsablePayloadRejected(String payload) {
        assertThrows(IllegalStateException.class, () -> listener.on(msg(payload)));
        verify(jobLifecycle, never()).promoteDelayed(any());
    }

    @Test
    void validStub_promoted() {
        var resp = mockResponse(Void.class);
        when(resp.isFailed()).thenReturn(false);
        when(jobLifecycle.promoteDelayed(any())).thenReturn(resp);

        listener.on(msg("{\"pipelineId\":1,\"stageIid\":1,\"jobIid\":1,\"attempt\":1}"));
        verify(jobLifecycle).promoteDelayed(any());
    }

    @Test
    void validStub_promoteFailed() {
        var resp = mockResponse(Void.class);
        when(resp.isFailed()).thenReturn(true);
        when(jobLifecycle.promoteDelayed(any())).thenReturn(resp);

        listener.on(msg("{\"pipelineId\":1,\"stageIid\":1,\"jobIid\":1,\"attempt\":1}"));
        verify(jobLifecycle).promoteDelayed(any());
    }
}
