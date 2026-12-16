/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import io.etcd.jetcd.Client;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.febit.common.rabbit.delay.RabbitDelayQueue;
import org.febit.lang.protocol.IResponse;

import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.workflow.component.etcd.EtcdFactory;
import org.febit.libci.platform.workflow.config.EtcdProps;
import org.febit.libci.platform.workflow.config.LifecycleAdvanceProps;
import org.febit.libci.platform.workflow.config.LifecycleHeartbeatProps;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.repository.JobPlanRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.LifecycleStateStore;
import org.febit.libci.platform.workflow.store.PipelineStore;
import org.febit.libci.platform.workflow.store.StageStore;

import lombok.RequiredArgsConstructor;

import java.net.URI;
import java.time.Duration;
import java.util.List;

import static org.mockito.Mockito.mock;

@RequiredArgsConstructor
final class LifecycleHarness {

    final PipelineLifecycle pipelineLifecycle;
    final JobLifecycle jobLifecycle;
    final LifecycleStateStore lifecycleStateStore;

    final PipelineStore pipelineStore;
    final StageStore stageStore;
    final JobStore jobStore;

    final RunnerStub runner;

    final PipelineRepo pipelineRepo;
    final JobPlanRepo jobPlanRepo;
    final JobAttemptRepo jobAttemptRepo;

    static LifecycleHarness wire(Client client) {
        var registry = new SimpleMeterRegistry();
        var factory = new EtcdFactory(client, registry, new EtcdProps(
                List.of(URI.create("http://localhost:2379")), null, null, "libci",
                3000L, 10_000L, 5_000L, 10_000L));

        var heartbeatProps = new LifecycleHeartbeatProps(
                new LifecycleHeartbeatProps.Runner(Duration.ofSeconds(40), 10_000),
                new LifecycleHeartbeatProps.Job(Duration.ofSeconds(30), 10_000)
        );
        // Repos are wired before the store so store.init can read the DB read-model.
        var pipelineRepo = mock(PipelineRepo.class);
        var jobPlanRepo = mock(JobPlanRepo.class);
        var jobAttemptRepo = mock(JobAttemptRepo.class);
        var stageStore = new StageStore(factory);
        var jobStore = new JobStore(factory, heartbeatProps);
        var pipelineStore = new PipelineStore(factory);

        var advanceProps = new LifecycleAdvanceProps(
                new LifecycleAdvanceProps.Retry(3, Duration.ofMillis(50)),
                new LifecycleAdvanceProps.Debounce(Duration.ofMillis(100), Duration.ofMillis(800), 100_000),
                new LifecycleAdvanceProps.DelayQueue("delayed-job"));
        var delayQueue = mock(RabbitDelayQueue.class);
        var support = new LifecycleSupport(advanceProps, delayQueue);

        var actor = mock(Actor.class);

        var enricher = new StateEnricher(actor);

        var lifecycleStateStore = new LifecycleStateStore(
                factory, pipelineRepo, jobAttemptRepo, jobPlanRepo, jobStore, pipelineStore, stageStore);
        var jobLifecycle = new JobLifecycle(lifecycleStateStore, enricher, support);
        var stageLifecycle = new StageLifecycle(lifecycleStateStore, jobLifecycle, enricher, support);
        var pipelineLifecycle = new PipelineLifecycle(
                lifecycleStateStore, jobLifecycle, stageLifecycle, enricher, support);

        return new LifecycleHarness(
                pipelineLifecycle,
                jobLifecycle,
                lifecycleStateStore,

                pipelineStore,
                stageStore,
                jobStore,
                RunnerStub.of(1L),

                pipelineRepo,
                jobPlanRepo,
                jobAttemptRepo
        );
    }

    IResponse<Void> trigger(PipelineStub stub) {
        var initial = pipelineLifecycle.init(stub).toResponse();
        if (initial.isFailed()) {
            return initial;
        }
        return pipelineLifecycle.start(stub).toResponse();
    }
}
