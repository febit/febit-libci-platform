/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.workflow.contract.state.JobStateSpec;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "iid",
        "attempt",
        "pipelineId",
})
public class JobStateVO {
    private Long jobId;
    private Long pipelineId;
    private Integer iid;
    private Integer stageIid;
    private int attempt;
    private JobAttemptStatus status;
    @Nullable
    private Long runnerId;
    @Nullable
    private Instant startedAt;
    @Nullable
    private Instant completedAt;
    @Nullable
    private Instant scheduledAt;
    @Nullable
    private Integer exitCode;
    @Nullable
    private String failureReason;
    private Long revision;

    public static JobStateVO of(JobStub stub, JobStateSpec state) {
        var vo = new JobStateVO();
        vo.setJobId(state.jobId());
        vo.setPipelineId(stub.pipelineId());
        vo.setIid(stub.jobIid());
        vo.setStageIid(stub.stageIid());
        vo.setAttempt(state.attempt());
        vo.setStatus(state.status());
        vo.setRunnerId(state.runnerId());
        vo.setStartedAt(state.startedAt());
        vo.setScheduledAt(state.scheduledAt());
        if (state.isTerminal()) {
            vo.setCompletedAt(state.completedAt());
            var result = state.result();
            if (result != null) {
                vo.setExitCode(result.exitCode());
                vo.setFailureReason(result.failureReason());
            }
        }
        return vo;
    }

    public static JobStateVO of(JobStub stub, JobStateSpec state, long revision) {
        var vo = of(stub, state);
        vo.setRevision(revision);
        return vo;
    }

    public static JobStateVO of(JobAttemptPO po) {
        var vo = new JobStateVO();
        vo.setJobId(po.getJobId());
        vo.setPipelineId(po.getPipelineId());
        vo.setIid(po.getJobIid());
        vo.setStageIid(po.getStageIid());
        vo.setAttempt(po.getAttempt());
        vo.setStatus(po.getStatus());
        vo.setRunnerId(po.getRunnerId());
        vo.setStartedAt(po.getStartedAt());
        vo.setScheduledAt(po.getScheduledAt());
        vo.setRevision(po.getStatusRevision());

        if (po.getStatus().isTerminal()) {
            vo.setCompletedAt(po.getCompletedAt());
            vo.setExitCode(po.getExitCode());
            vo.setFailureReason(po.getFailureReason());
        }

        return vo;
    }

    public JobAttemptStub attemptStub() {
        return new JobAttemptStub(pipelineId, stageIid, iid, attempt);
    }

    @JsonIgnore
    public boolean isScheduled() {
        return status == JobAttemptStatus.SCHEDULED;
    }
}
