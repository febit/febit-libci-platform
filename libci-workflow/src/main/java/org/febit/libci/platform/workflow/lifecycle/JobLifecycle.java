/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.workflow.contract.model.JobClaimResult;
import org.febit.libci.platform.workflow.contract.model.JobReport;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.state.JobStateSpec;
import org.febit.libci.platform.workflow.contract.state.PipelineStateSpec;
import org.febit.libci.platform.workflow.contract.state.StageStateSpec;

public interface JobLifecycle<
        P extends PipelineStateSpec,
        S extends StageStateSpec,
        J extends JobStateSpec> {

    JobClaimResult claim(JobAttemptStub attempt, RunnerStub runner);

    LifecycleResult<Void> confirmManual(JobAttemptStub attempt);

    LifecycleResult<Void> promoteDelayed(JobAttemptStub attempt);

    LifecycleResult<Void> complete(JobReport report);

    LifecycleResult<Void> cancel(JobAttemptStub attempt, String reason);
}
