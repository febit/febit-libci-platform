/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.pipeline;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.console.model.aware.PipelineAware;
import org.febit.libci.platform.console.model.lite.PipelineLiteVO;
import org.febit.libci.platform.workflow.contract.model.PipelineStateVO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static org.febit.lang.util.Defaults.nvl;

@lombok.Getter
@lombok.Setter
public class HoldoutPipelineVO implements PipelineAware {

    private Long pipelineId;
    private PipelineStatus status;
    private int stageCount;
    private int currentStageIid;
    private Instant initiatedAt;
    @Nullable
    private Instant startedAt;
    @Nullable
    private Instant completedAt;
    private long revision;
    @Nullable
    private PipelineLiteVO pipeline;

    public static HoldoutPipelineVO of(PipelineStateVO state) {
        var vo = new HoldoutPipelineVO();
        vo.setPipelineId(state.getPipelineId());
        vo.setStatus(state.getStatus());
        vo.setStageCount(state.getStageCount());
        vo.setCurrentStageIid(state.getStageIid());
        vo.setInitiatedAt(state.getInitiatedAt());
        vo.setStartedAt(state.getStartedAt());
        vo.setCompletedAt(state.getCompletedAt());
        vo.setRevision(nvl(state.getRevision(), 0L));
        return vo;
    }
}
