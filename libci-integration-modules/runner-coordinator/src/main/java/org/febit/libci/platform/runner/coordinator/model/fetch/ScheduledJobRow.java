/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.fetch;

import org.febit.libci.platform.workflow.contract.model.JobStateVO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

@lombok.Builder(
        builderClassName = "Builder"
)
public record ScheduledJobRow(
        long jobId,
        int attempt,
        long pipelineId,
        int stageIid,
        int jobIid,
        @Nullable Long projectId,
        @Nullable Long gitRepoId,
        @lombok.NonNull List<String> tags,
        int tagCount,
        boolean protectedRef,
        boolean sharedEnabled,
        int timeoutSec,
        Instant scheduledAt,
        long stateRevision,
        int failCount
) {

    public Id id() {
        return new Id(jobId, attempt);
    }

    public JobSignal toSignal() {
        return new JobSignal(projectId, gitRepoId, sharedEnabled);
    }

    public record Id(long jobId, int attempt) {

        public static Id of(JobStateVO r) {
            return new Id(r.getJobId(), r.getAttempt());
        }
    }
}
