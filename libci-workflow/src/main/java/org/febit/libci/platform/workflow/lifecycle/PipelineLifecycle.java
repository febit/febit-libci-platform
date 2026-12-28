/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.state.JobStateSpec;
import org.febit.libci.platform.workflow.contract.state.PipelineStateSpec;
import org.febit.libci.platform.workflow.contract.state.StageStateSpec;

import java.util.List;

public interface PipelineLifecycle<
        P extends PipelineStateSpec,
        S extends StageStateSpec,
        J extends JobStateSpec> {

    LifecycleResult<Void> init(PipelineStub stub);

    LifecycleResult<Void> start(PipelineStub stub);

    LifecycleResult<P> advance(PipelineStub stub);

    LifecycleResult<Void> advanceStage(StageStub stub);

    LifecycleResult<Void> failStuck(PipelineStub stub);

    LifecycleResult<Void> cancel(PipelineStub stub);

    LifecycleResult<List<JobAttemptStub>> retry(PipelineStub stub, List<JobStub> selectedJobs);
}
