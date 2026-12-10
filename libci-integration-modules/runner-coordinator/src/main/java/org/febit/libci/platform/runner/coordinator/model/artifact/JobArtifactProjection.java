/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.artifact;

import org.febit.libci.platform.common.domain.artifact.DotenvReport;
import org.febit.libci.platform.common.domain.job.JobAttemptTrait;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

@lombok.Getter
@lombok.Setter
public class JobArtifactProjection implements JobAttemptTrait {
    private UUID id;
    private Long pipelineId;
    private Long jobId;
    private Integer jobIid;
    private Integer stageIid;
    private Integer attempt;
    private Long size;
    private String fileName;
    private String jobName;
    @Nullable
    private List<DotenvReport> dotenvReports;
}
