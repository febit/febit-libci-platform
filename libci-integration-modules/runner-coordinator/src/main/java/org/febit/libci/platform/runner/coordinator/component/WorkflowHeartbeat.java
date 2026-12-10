/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.component;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.workflow.client.WfJobApi;
import org.febit.libci.platform.workflow.client.WfRunnerApi;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class WorkflowHeartbeat {

    private final WfRunnerApi runnerApi;
    private final WfJobApi jobApi;

    public void runner(long runnerId) {
        try {
            runnerApi.heartbeat(runnerId);
        } catch (RuntimeException e) {
            log.warn("[Heartbeat] Runner heartbeat failed runner={}", runnerId, e);
        }
    }

    public void job(JobAttemptStub attempt) {
        try {
            jobApi.heartbeat(attempt.pipelineId(), attempt.stageIid(), attempt.jobIid());
        } catch (RuntimeException e) {
            log.warn("[Heartbeat] Job heartbeat failed attempt={}", attempt, e);
        }
    }
}
