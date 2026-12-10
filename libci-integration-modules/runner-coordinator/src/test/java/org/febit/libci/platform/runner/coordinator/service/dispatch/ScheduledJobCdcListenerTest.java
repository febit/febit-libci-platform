/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service.dispatch;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import org.febit.libci.platform.common.domain.cdc.CdcChange;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.workflow.contract.CdcConst;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.store.Keys;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ScheduledJobCdcListenerTest {

    @Mock
    private ScheduledJobIndex jobIndex;

    @InjectMocks
    private ScheduledJobCdcListener listener;

    private static Message jobMessage() {
        var stub = JobStub.of(10L, 1, 1);
        var state = JobState.builder()
                .jobId(1L)
                .stageIid(1)
                .jobIid(1)
                .attempt(1)
                .status(JobAttemptStatus.SCHEDULED)
                .retryMax(0)
                .dependencies(List.of())
                .dependents(List.of())
                .when(RunWhen.ALWAYS)
                .initiatedAt(Instant.EPOCH)
                .scheduledAt(Instant.EPOCH)
                .build();
        var change = new CdcChange(
                CdcConst.Rules.JOBS, CdcChange.Kind.PUT, null, null, null,
                Keys.Schemas.JOB.format(stub),
                JacksonUtils.jsonify(state), null,
                null, 100L, null, null
        );
        var props = new MessageProperties();
        props.setReceivedRoutingKey(CdcConst.Rules.JOBS);
        return new Message(JacksonUtils.jsonify(change).getBytes(StandardCharsets.UTF_8), props);
    }

    @Test
    void delegatesJobEventToTheIndex() {
        listener.on(jobMessage());

        verify(jobIndex).onEvent(any());
    }

    @Test
    void ignoresMessagesThatAreNotCdcEvents() {
        var props = new MessageProperties();
        props.setReceivedRoutingKey("workflow.cdc.v1.jobs");

        assertDoesNotThrow(
                () -> listener.on(new Message("{not-json".getBytes(StandardCharsets.UTF_8), props))
        );
        verifyNoInteractions(jobIndex);
    }

    @Test
    void ignoresEnvelopesWithoutAKnownRule() {
        var props = new MessageProperties();
        props.setReceivedRoutingKey("workflow.cdc.v1.jobs");

        assertDoesNotThrow(
                () -> listener.on(new Message("{\"rule\":\"unknown\"}".getBytes(StandardCharsets.UTF_8), props))
        );
        verifyNoInteractions(jobIndex);
    }

    @Test
    void ignoresHeartbeatPutWithoutJobEvent() {
        var stub = JobStub.of(10L, 1, 1);
        var change = new CdcChange(
                CdcConst.Rules.JOBS, CdcChange.Kind.PUT, null, null, null,
                Keys.Schemas.JOB_HEARTBEAT.format(stub), "{}", null,
                null, 100L, null, null
        );
        var props = new MessageProperties();
        props.setReceivedRoutingKey(CdcConst.RoutingKeys.JOBS);

        assertDoesNotThrow(
                () -> listener.on(new Message(JacksonUtils.jsonify(change).getBytes(StandardCharsets.UTF_8), props))
        );
        verifyNoInteractions(jobIndex);
    }
}
