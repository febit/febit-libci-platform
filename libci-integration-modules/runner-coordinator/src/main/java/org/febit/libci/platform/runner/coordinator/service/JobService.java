/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.runner.coordinator.component.WorkflowHeartbeat;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestForm;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO;
import org.febit.libci.platform.runner.coordinator.repository.RunnerRepo;
import org.febit.libci.platform.runner.coordinator.service.dispatch.JobDispatcher;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.time.Duration;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class JobService {

    private final RunnerService runnerService;
    private final WorkflowHeartbeat heartbeat;
    private final RunnerRepo runnerRepo;
    private final RunnerFetchCriteriaCache runnerFetchCriteriaCache;
    private final JobDispatcher dispatcher;
    private final JobRequestComposer composer;

    @Nullable
    public JobRequestVO request(RunnerStub runner, JobRequestForm form) {
        runnerService.bindSystemId(runner, form.systemId());
        heartbeat.runner(runner.id());
        runnerRepo.patch(runner.id(), form.info());
        runnerFetchCriteriaCache.evict(runner.id());
        var criteria = runnerFetchCriteriaCache.criteria(runner.id());
        var fetchStart = System.nanoTime();
        var state = dispatcher.fetch(criteria);
        var fetchMs = Duration.ofNanos(System.nanoTime() - fetchStart).toMillis();
        if (state == null) {
            log.debug(
                    "[JobReq] No job assigned (queue empty or no eligible candidate) runner={} scope={} tags={} wait={}ms",
                    runner.id(), criteria.scope(), criteria.tags(), fetchMs
            );
            return null;
        }
        JobRequestVO result;
        try {
            // Never swallow the failure.
            result = composer.assemble(state, runner);
        } catch (RuntimeException e) {
            log.error(
                    "[JobReq] Failed to build job response jobId={} attempt={}",
                    state.getJobId(), state.getAttempt(), e
            );
            throw e;
        }
        log.info(
                "[JobReq] Job assigned runner={} jobId={} attempt={} wait={}ms",
                runner.id(), state.getJobId(), state.getAttempt(), fetchMs
        );
        return result;
    }
}
