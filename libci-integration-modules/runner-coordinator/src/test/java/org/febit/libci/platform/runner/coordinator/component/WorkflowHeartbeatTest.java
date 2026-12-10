/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.component;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.workflow.client.WfJobApi;
import org.febit.libci.platform.workflow.client.WfRunnerApi;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class WorkflowHeartbeatTest {

    private static final long RUNNER_ID = 5L;
    private static final JobAttemptStub ATTEMPT = new JobAttemptStub(10L, 1, 7, 2);

    @Mock
    private WfRunnerApi runnerApi;
    @Mock
    private WfJobApi jobApi;

    @InjectMocks
    private WorkflowHeartbeat heartbeat;

    @Test
    void beatsForTheRunner() {
        heartbeat.runner(RUNNER_ID);

        verify(runnerApi).heartbeat(RUNNER_ID);
    }

    @Test
    void beatsForTheAttempt() {
        heartbeat.job(ATTEMPT);

        verify(jobApi).heartbeat(ATTEMPT.pipelineId(), ATTEMPT.stageIid(), ATTEMPT.jobIid());
    }

    @Test
    void swallowsAFailedRunnerBeat() {
        doThrow(new IllegalStateException("workflow down")).when(runnerApi).heartbeat(RUNNER_ID);

        assertDoesNotThrow(() -> heartbeat.runner(RUNNER_ID));
    }

    @Test
    void swallowsAFailedJobBeat() {
        doThrow(new IllegalStateException("workflow down"))
                .when(jobApi).heartbeat(ATTEMPT.pipelineId(), ATTEMPT.stageIid(), ATTEMPT.jobIid());

        assertDoesNotThrow(() -> heartbeat.job(ATTEMPT));
    }
}
