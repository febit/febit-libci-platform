/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.pipeline;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;

import java.util.Map;

@lombok.Getter
@lombok.Setter
public class PipelineStatsVO {

    private int all;
    private int running;
    private int success;
    private int failed;
    private int canceled;

    public static PipelineStatsVO of(Map<PipelineStatus, Integer> counts) {
        var vo = new PipelineStatsVO();
        vo.setAll(counts.values().stream().mapToInt(Integer::intValue).sum());
        vo.setRunning(counts.getOrDefault(PipelineStatus.RUNNING, 0));
        vo.setSuccess(counts.getOrDefault(PipelineStatus.SUCCESS, 0));
        vo.setFailed(counts.getOrDefault(PipelineStatus.FAILED, 0));
        vo.setCanceled(counts.getOrDefault(PipelineStatus.CANCELED, 0));
        return vo;
    }
}
