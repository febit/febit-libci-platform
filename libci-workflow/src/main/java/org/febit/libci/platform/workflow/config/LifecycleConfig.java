/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.lifecycle.Lifecycle;
import org.febit.libci.platform.workflow.lifecycle.LifecycleFactory;
import org.febit.libci.platform.workflow.store.LifecycleStoreImpl;
import org.febit.libci.platform.workflow.support.LifecycleSupport;
import org.febit.libci.platform.workflow.support.StateTransitionsImpl;

@Configuration
public class LifecycleConfig {

    @Bean
    Lifecycle<PipelineState, StageState, JobState> lifecycle(
            LifecycleStoreImpl store,
            StateTransitionsImpl transitions,
            LifecycleSupport support
    ) {
        return LifecycleFactory.<PipelineState, StageState, JobState>create()
                .store(store)
                .transitions(transitions)
                .retryExecutor(support)
                .delayScheduler(support)
                .build();
    }
}
