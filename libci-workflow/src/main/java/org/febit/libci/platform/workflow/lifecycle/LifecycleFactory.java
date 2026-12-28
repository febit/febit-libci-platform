/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.libci.platform.workflow.contract.state.JobStateSpec;
import org.febit.libci.platform.workflow.contract.state.PipelineStateSpec;
import org.febit.libci.platform.workflow.contract.state.StageStateSpec;
import org.febit.libci.platform.workflow.contract.store.LifecycleStore;

public class LifecycleFactory {

    @lombok.Builder(
            builderMethodName = "create",
            builderClassName = "Creator"
    )
    private static <
            P extends PipelineStateSpec,
            S extends StageStateSpec,
            J extends JobStateSpec> Lifecycle<P, S, J> create0(
            @lombok.NonNull LifecycleStore<P, S, J> store,
            @lombok.NonNull StateTransitions<P, S, J> transitions,
            @lombok.NonNull RetryExecutor retryExecutor,
            @lombok.NonNull DelayScheduler delayScheduler
    ) {
        var job = new JobLifecycleImpl<>(store, transitions, delayScheduler);
        var stage = new StageLifecycle<>(store, job, transitions, retryExecutor);
        var pipeline = new PipelineLifecycleImpl<>(store, job, stage, transitions, retryExecutor);
        return new LifecycleImpl<>(job, pipeline);
    }
}
