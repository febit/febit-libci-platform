/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.lang.protocol.IResponse;

import org.febit.libci.platform.common.domain.operation.ActorImpl;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.support.StateTransitionsImpl;

import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.function.Function;

@RequiredArgsConstructor
final class LifecycleHarness {

    final PipelineLifecycle<PipelineState, StageState, JobState> pipelineLifecycle;
    final JobLifecycle<PipelineState, StageState, JobState> jobLifecycle;
    final LocalLifecycleStore stateStore;

    final RunnerStub runner;

    static LifecycleHarness wire() {
        var stateStore = new LocalLifecycleStore();
        RetryExecutor retryExecutor = new RetryExecutor() {
            @Override
            public <K, V> LifecycleResult<V> withRetry(K stub, Function<K, LifecycleResult<V>> action) {
                return action.apply(stub);
            }
        };
        DelayScheduler delayScheduler = (attempt, until) -> {
        };

        var lifecycle = LifecycleFactory.<PipelineState, StageState, JobState>create()
                .store(stateStore)
                .transitions(new StateTransitionsImpl(new ActorImpl(ActorType.SYSTEM, "local-test", null)))
                .retryExecutor(retryExecutor)
                .delayScheduler(delayScheduler)
                .build();

        return new LifecycleHarness(
                lifecycle.pipeline(),
                lifecycle.job(),
                stateStore,
                RunnerStub.of(1L)
        );
    }

    void register(PipelineStub pipe, PipelinePO pipeline, List<JobPlanPO> plans, List<JobAttemptPO> attempts) {
        stateStore.register(pipe, pipeline, plans, attempts);
    }

    IResponse<Void> trigger(PipelineStub stub) {
        var initial = pipelineLifecycle.init(stub).toResponse();
        if (initial.isFailed()) {
            return initial;
        }
        return pipelineLifecycle.start(stub).toResponse();
    }
}
