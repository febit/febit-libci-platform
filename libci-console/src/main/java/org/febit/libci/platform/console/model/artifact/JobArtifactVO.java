/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.artifact;

import org.febit.libci.platform.common.domain.artifact.JobArtifactType;
import org.febit.libci.platform.jmodel.po.JobArtifactPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

/*
 * Display metadata only: internal fields such as the storage path must never be added here.
 */
@lombok.Getter
@lombok.Setter
public class JobArtifactVO {

    private UUID id;
    private Long jobId;
    private int attempt;
    @Nullable
    private String fileName;
    private long size;
    private JobArtifactType type;
    @Nullable
    private String format;
    private Instant createdAt;

    public static JobArtifactVO of(JobArtifactPO po) {
        JobArtifactVO vo = new JobArtifactVO();
        vo.setId(po.getId());
        vo.setJobId(po.getJobId());
        vo.setAttempt(po.getJobAttempt());
        vo.setFileName(po.getFileName());
        vo.setSize(po.getSize());
        vo.setType(JobArtifactType.of(po.getType()));
        vo.setFormat(po.getFormat());
        vo.setCreatedAt(po.getCreatedAt());
        return vo;
    }
}
