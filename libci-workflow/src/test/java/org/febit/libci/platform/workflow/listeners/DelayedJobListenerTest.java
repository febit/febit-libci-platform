/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.listeners;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.workflow.config.rabbit.DelayedJobRabbitConfig;
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.lifecycle.JobLifecycle;
import org.febit.libci.platform.workflow.lifecycle.Lifecycle;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DelayedJobListenerTest {

    @Mock
    private Lifecycle<PipelineState, StageState, JobState> lifecycle;
    @Mock
    private JobLifecycle<PipelineState, StageState, JobState> jobLifecycle;

    @BeforeEach
    void setUp() {
        lenient().when(lifecycle.job()).thenReturn(jobLifecycle);
    }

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
        when(jobLifecycle.promoteDelayed(any())).thenReturn(LifecycleResult.ok());

        listener.on(msg("{\"pipelineId\":1,\"stageIid\":1,\"jobIid\":1,\"attempt\":1}"));
        verify(jobLifecycle).promoteDelayed(any());
    }

    @Test
    void validStub_promoteFailed() {
        when(jobLifecycle.promoteDelayed(any())).thenReturn(LifecycleResult.failed(
                LifecycleErrors.LIFECYCLE_JOB_STATE_CONFLICT, "boom"));

        listener.on(msg("{\"pipelineId\":1,\"stageIid\":1,\"jobIid\":1,\"attempt\":1}"));
        verify(jobLifecycle).promoteDelayed(any());
    }
}
