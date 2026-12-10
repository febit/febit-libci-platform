/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.febit.libci.platform.common.domain.job.JobAttemptTrait;
import org.febit.libci.platform.jmodel.table.TJobAttempt;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;

import java.util.UUID;

@Entity
@lombok.Getter
@lombok.Setter
@lombok.ToString
public class JobAttemptTraitImpl implements JobAttemptTrait {
    @Column(name = TJobAttempt.Columns.ID)
    private UUID id;
    @Column(name = TJobAttempt.Columns.JOB_ID)
    private Long jobId;
    @Column(name = TJobAttempt.Columns.JOB_IID)
    private Integer jobIid;
    @Column(name = TJobAttempt.Columns.STAGE_IID)
    private Integer stageIid;
    @Column(name = TJobAttempt.Columns.PIPELINE_ID)
    private Long pipelineId;
    @Column(name = TJobAttempt.Columns.ATTEMPT)
    private Integer attempt;
}
