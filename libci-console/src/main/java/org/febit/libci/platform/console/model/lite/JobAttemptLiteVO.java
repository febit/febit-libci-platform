/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.lite;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.console.model.aware.RunnerAware;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
})
public class JobAttemptLiteVO implements RunnerAware {

    private UUID id;
    private Long pipelineId;
    private Integer jobIid;
    private Long jobId;
    private Long jobPlanId;
    private Integer attempt;
    private Boolean latest;
    private Boolean failureAllowed;
    private JobAttemptStatus status;
    private Long statusRevision;
    @Nullable
    private Long runnerId;
    @Nullable
    private RunnerLiteVO runner;
    @Nullable
    private Instant scheduledAt;
    @Nullable
    private Instant startedAt;
    @Nullable
    private Instant completedAt;
    @Nullable
    private Integer exitCode;
    @Nullable
    private String failureReason;

    @Nullable
    private Instant manualConfirmedAt;
    private String manualConfirmedBy;

    public static JobAttemptLiteVO of(JobAttemptPO po) {
        var vo = new JobAttemptLiteVO();
        vo.setJobIid(po.getJobIid());
        vo.setId(po.getId());
        vo.setJobId(po.getJobId());
        vo.setJobPlanId(po.getJobPlanId());
        vo.setPipelineId(po.getPipelineId());
        vo.setAttempt(po.getAttempt());
        vo.setLatest(po.getLatest());
        vo.setFailureAllowed(po.getFailureAllowed());
        vo.setStatus(po.getStatus());
        vo.setStatusRevision(po.getStatusRevision());
        vo.setRunnerId(po.getRunnerId());
        vo.setScheduledAt(po.getScheduledAt());
        vo.setStartedAt(po.getStartedAt());
        vo.setCompletedAt(po.getCompletedAt());
        vo.setExitCode(po.getExitCode());
        vo.setFailureReason(po.getFailureReason());
        vo.setManualConfirmedAt(po.getManualConfirmedAt());
        vo.setManualConfirmedBy(po.getManualConfirmedBy());
        return vo;
    }
}
