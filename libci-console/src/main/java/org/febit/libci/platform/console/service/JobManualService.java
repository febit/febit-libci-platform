/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.lang.protocol.IResponse;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.console.assembler.JobAssembler;
import org.febit.libci.platform.console.model.activity.data.JobCanceledData;
import org.febit.libci.platform.console.model.activity.data.JobManualConfirmedData;
import org.febit.libci.platform.console.model.activity.data.JobManualRejectedData;
import org.febit.libci.platform.console.model.activity.data.JobRetriedData;
import org.febit.libci.platform.console.model.audit.data.JobCanceledAuditData;
import org.febit.libci.platform.console.model.audit.data.JobRetriedAuditData;
import org.febit.libci.platform.console.model.job.JobVO;
import org.febit.libci.platform.console.repository.JobRepo;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.workflow.client.WfJobApi;

import org.jspecify.annotations.Nullable;

import java.util.function.BiFunction;
import java.util.function.Function;

@Service
@lombok.RequiredArgsConstructor
public class JobManualService {

    private static final String CANCEL_REASON = "canceled by api";

    private final WfJobApi workflowApi;
    private final JobRepo jobRepo;
    private final JobAssembler jobAssembler;
    private final Activities activities;
    private final Audits audits;
    private final ArchivedGuard guard;

    public IResponse<Void> confirm(Long jobId, Integer attempt) {
        return apply(jobId, attempt, workflowApi::manualConfirm, JobManualService::confirmed);
    }

    public IResponse<Void> reject(Long jobId, Integer attempt) {
        return apply(jobId, attempt, workflowApi::manualCancel, JobManualService::rejected);
    }

    public IResponse<Void> cancel(Long jobId, Integer attempt) {
        return apply(jobId, attempt, (id, att) -> workflowApi.cancel(id, att, CANCEL_REASON), JobManualService::canceled);
    }

    public IResponse<Void> adminCancel(Long jobId, Integer attempt) {
        var result = cancel(jobId, attempt);
        if (result.isSuccess()) {
            audits.publish(JobCanceledAuditData.builder()
                    .jobId(jobId)
                    .attempt(attempt)
                    .toEvent(ObjectRef.of(jobId, null))
            );
        }
        return result;
    }

    public IResponse<JobAttemptStub> adminRetry(Long jobId, Integer attempt) {
        var result = retry(jobId, attempt);
        if (result.isSuccess()) {
            audits.publish(JobRetriedAuditData.builder()
                    .jobId(jobId)
                    .attempt(attempt)
                    .toEvent(ObjectRef.of(jobId, null))
            );
        }
        return result;
    }

    public IResponse<JobAttemptStub> retry(Long jobId, Integer attempt) {
        return apply(jobId, attempt, workflowApi::retry, JobManualService::retried);
    }

    private <T> IResponse<T> apply(
            Long jobId,
            Integer attempt,
            BiFunction<Long, Integer, IResponse<T>> action,
            Function<JobVO, ProjectActivityEvent.Builder> event
    ) {
        var po = jobRepo.require(jobId);
        guard.requireProjectActive(po.getProjectId());
        guard.requireRepoActive(po.getGitRepoId());
        var job = jobAssembler.vo(po);
        var result = action.apply(jobId, attempt);
        if (result.isFailed()) {
            return result;
        }
        activities.publishAfterCommit(event.apply(job));
        return result;
    }

    private static ProjectActivityEvent.Builder confirmed(JobVO job) {
        var name = jobName(job);
        return JobManualConfirmedData.builder()
                .jobName(name)
                .jobIid(job.getIid())
                .pipelineIid(pipelineIid(job))
                .stage(jobStage(job))
                .toEvent(job.getProjectId(), ObjectRef.of(job.getId(), name));
    }

    private static ProjectActivityEvent.Builder rejected(JobVO job) {
        var name = jobName(job);
        return JobManualRejectedData.builder()
                .jobName(name)
                .jobIid(job.getIid())
                .pipelineIid(pipelineIid(job))
                .stage(jobStage(job))
                .toEvent(job.getProjectId(), ObjectRef.of(job.getId(), name));
    }

    private static ProjectActivityEvent.Builder canceled(JobVO job) {
        var name = jobName(job);
        return JobCanceledData.builder()
                .jobName(name)
                .jobIid(job.getIid())
                .pipelineIid(pipelineIid(job))
                .stage(jobStage(job))
                .toEvent(job.getProjectId(), ObjectRef.of(job.getId(), name));
    }

    private static ProjectActivityEvent.Builder retried(JobVO job) {
        var name = jobName(job);
        return JobRetriedData.builder()
                .jobName(name)
                .jobIid(job.getIid())
                .pipelineIid(pipelineIid(job))
                .stage(jobStage(job))
                .toEvent(job.getProjectId(), ObjectRef.of(job.getId(), name));
    }

    private static String jobName(JobVO job) {
        var plan = job.getJobPlan();
        return plan != null && plan.getName() != null ? plan.getName() : "#" + job.getId();
    }

    private static @Nullable Integer pipelineIid(JobVO job) {
        var pipeline = job.getPipeline();
        return pipeline != null ? pipeline.getIid() : null;
    }

    private static @Nullable String jobStage(JobVO job) {
        var plan = job.getJobPlan();
        return plan != null ? plan.getStage() : null;
    }
}
