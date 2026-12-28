/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.contract.state.JobStateSpec;
import org.febit.libci.platform.workflow.contract.state.PipelineStateSpec;
import org.febit.libci.platform.workflow.contract.state.Result;
import org.febit.libci.platform.workflow.contract.state.StageStateSpec;

import java.time.Instant;

public interface StateTransitions<
        P extends PipelineStateSpec,
        S extends StageStateSpec,
        J extends JobStateSpec> {

    P advance(P prev, PipelineStatus target);

    P advance(P prev, PipelineStatus target, int stageIid);

    S advance(S prev, StageStatus target, StageFate fate);

    J onRetry(J prev);

    J onSchedule(J prev);

    J onManualConfirm(J prev);

    J onDelay(J prev, Instant delayedUntil);

    J onManual(J prev);

    J onSkip(J prev, String reason);

    J onClaim(J prev, RunnerStub runner);

    J onCanceling(J prev);

    J onCanceled(J prev, String reason);

    J onRecoverSkipped(J prev);

    J onReportTerminal(J prev, JobAttemptStatus target, Result result, Instant completedAt);
}
