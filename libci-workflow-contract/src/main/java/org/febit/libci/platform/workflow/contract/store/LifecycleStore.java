/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.store;

import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.state.JobStateCell;
import org.febit.libci.platform.workflow.contract.state.JobStateSpec;
import org.febit.libci.platform.workflow.contract.state.PipelineStateCell;
import org.febit.libci.platform.workflow.contract.state.PipelineStateSpec;
import org.febit.libci.platform.workflow.contract.state.RelationState;
import org.febit.libci.platform.workflow.contract.state.RelationStateCell;
import org.febit.libci.platform.workflow.contract.state.StageStateCell;
import org.febit.libci.platform.workflow.contract.state.StageStateSpec;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.OptionalLong;

public interface LifecycleStore<
        P extends PipelineStateSpec,
        S extends StageStateSpec,
        J extends JobStateSpec> {

    @Nullable
    PipelineStateCell<P> find(PipelineStub stub);

    @Nullable
    StageStateCell<S> find(StageStub stub);

    @Nullable
    JobStateCell<J> find(JobStub stub);

    @Nullable
    JobStateCell<J> find(JobAttemptStub stub);

    List<StageStateCell<S>> stagesIn(PipelineStub pipe);

    List<JobStateCell<J>> jobsIn(StageStub stage);

    List<JobStateCell<J>> jobsIn(PipelineStub pipe);

    List<RelationStateCell<RelationState>> relationsIn(JobStub job);

    OptionalLong commit(Change<?, ?>... changes);

    OptionalLong commit(List<Change<?, ?>> changes);

    LifecycleResult<Void> init(PipelineStub stub);

    void initRetry(List<J> states);

    JobAttrs requireJobAttrs(long jobId);

    List<Change<?, ?>> relationChanges(JobStub job, J state);
}
