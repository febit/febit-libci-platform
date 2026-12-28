/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.workflow.contract.model.JobClaimResult;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.store.LifecycleStore;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LifecycleFactoryTest {

    @Mock
    private LifecycleStore<PipelineState, StageState, JobState> store;
    @Mock
    private StateTransitions<PipelineState, StageState, JobState> transitions;
    @Mock
    private RetryExecutor retryExecutor;
    @Mock
    private DelayScheduler delayScheduler;

    private LifecycleFactory.Creator<PipelineState, StageState, JobState> creator() {
        return LifecycleFactory.<PipelineState, StageState, JobState>create()
                .store(store)
                .transitions(transitions)
                .retryExecutor(retryExecutor)
                .delayScheduler(delayScheduler);
    }

    @Test
    void build_rejectsMissingDependencies() {
        var base = LifecycleFactory.<PipelineState, StageState, JobState>create()
                .transitions(transitions)
                .retryExecutor(retryExecutor)
                .delayScheduler(delayScheduler);
        assertThatNullPointerException().isThrownBy(base::build);

        assertThatNullPointerException().isThrownBy(() ->
                LifecycleFactory.<PipelineState, StageState, JobState>create()
                        .store(store).retryExecutor(retryExecutor).delayScheduler(delayScheduler).build());
        assertThatNullPointerException().isThrownBy(() ->
                LifecycleFactory.<PipelineState, StageState, JobState>create()
                        .store(store).transitions(transitions).delayScheduler(delayScheduler).build());
        assertThatNullPointerException().isThrownBy(() ->
                LifecycleFactory.<PipelineState, StageState, JobState>create()
                        .store(store).transitions(transitions).retryExecutor(retryExecutor).build());
    }

    @Test
    void build_wiresJobAndPipelineOverSameStore() {
        when(retryExecutor.withRetry(any(), any())).thenAnswer(inv ->
                ((Function<?, ?>) inv.getArgument(1)).apply(inv.getArgument(0)));
        var pipe = PipelineStub.of(1L);
        when(store.find(pipe)).thenReturn(null);

        var lifecycle = creator().build();

        assertThat(lifecycle.job()).isNotNull();
        assertThat(lifecycle.pipeline()).isNotNull();

        assertThatThrownBy(() -> lifecycle.pipeline().advance(pipe))
                .isInstanceOf(BusinessException.class);
        var attempt = JobAttemptStub.of(JobStub.of(1L, 1, 1), 1);
        assertThat(lifecycle.job().claim(attempt, RunnerStub.of(1L)))
                .isEqualTo(JobClaimResult.Rejected.NOT_FOUND);

        verify(store).find(pipe);
        verify(store).find(attempt);
    }

    @Test
    void facades_areProxyableForBusinessAspects() {
        var lifecycle = creator().build();
        var invocations = new ArrayList<String>();
        var proxy = (Lifecycle<PipelineState, StageState, JobState>) Proxy.newProxyInstance(
                Lifecycle.class.getClassLoader(),
                new Class<?>[]{Lifecycle.class},
                (p, method, args) -> {
                    invocations.add(method.getName());
                    return method.invoke(lifecycle, args);
                });

        assertThat(proxy.job()).isSameAs(lifecycle.job());
        assertThat(proxy.pipeline()).isSameAs(lifecycle.pipeline());
        assertThat(invocations).containsExactly("job", "pipeline");

        var jobProxy = (JobLifecycle<PipelineState, StageState, JobState>) Proxy.newProxyInstance(
                JobLifecycle.class.getClassLoader(),
                new Class<?>[]{JobLifecycle.class},
                (p, method, args) -> LifecycleResult.ok());
        assertThat(jobProxy.cancel(JobAttemptStub.of(JobStub.of(1L, 1, 1), 1), "reason").isOk()).isTrue();
    }
}
