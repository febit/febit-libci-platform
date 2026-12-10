/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.febit.boot.util.AuthErrors;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.runner.coordinator.repository.JobAttemptRepo;

import org.jspecify.annotations.Nullable;

import java.util.Objects;

@Component
@lombok.RequiredArgsConstructor
public class JobAuthing {

    private final AppAuth auth;
    private final JobAttemptRepo attemptRepo;

    /**
     * The token's own attempt, which must still be the current generation: a token of a retired attempt must not
     * keep writing to the retired row.
     */
    public JobAttemptStub verify() {
        return JobAttemptStub.of(requireCurrent(null));
    }

    public JobAttemptStub verify(Long jobId) {
        return JobAttemptStub.of(requireCurrent(jobId));
    }

    /**
     * Like {@link #verify(Long)}, and the attempt must still accept writes: once terminal, the trace and the final
     * report are already recorded and any further request is a replay.
     */
    public JobAttemptStub verifyWritable(Long jobId) {
        var attempt = requireCurrent(jobId);
        AuthErrors.FORBIDDEN.whenFalse(!attempt.getStatus().isTerminal(),
                "Forbidden: job attempt already finished");
        return JobAttemptStub.of(attempt);
    }

    public RunnerStub runner() {
        var runnerId = auth.sid();
        AuthErrors.UNAUTHORIZED.whenNull(runnerId, "Unauthorized: runner id is required");
        assert runnerId != null;
        return RunnerStub.of(runnerId);
    }

    private JobAttemptPO requireCurrent(@Nullable Long jobId) {
        AuthErrors.FORBIDDEN.whenFalse(auth.kind().isRunnerJob(),
                "Forbidden: not a runner job token");
        var tokenJobId = auth.attrs().jobId();
        var jobAttempt = auth.attrs().jobAttempt();
        AuthErrors.UNAUTHORIZED.whenNull(tokenJobId, "Unauthorized: job id is required");
        AuthErrors.UNAUTHORIZED.whenNull(jobAttempt, "Unauthorized: job attempt id is required");
        assert jobAttempt != null && tokenJobId != null;
        // The token is authentic, it just does not cover this job: 403, and never reveal whether the job exists.
        if (jobId != null) {
            AuthErrors.FORBIDDEN.whenFalse(Objects.equals(tokenJobId, jobId),
                    "Forbidden: job id mismatch");
        }
        var attempt = attemptRepo.require(tokenJobId, jobAttempt);
        AuthErrors.FORBIDDEN.whenFalse(attempt.getLatest(),
                "Forbidden: job attempt superseded");
        return attempt;
    }
}
