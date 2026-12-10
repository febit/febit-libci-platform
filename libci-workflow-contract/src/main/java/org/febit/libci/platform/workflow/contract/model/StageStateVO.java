/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.jmodel.po.StagePO;
import org.febit.libci.platform.workflow.contract.state.StageState;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "iid",
})
public class StageStateVO {
    private Integer iid;
    private StageStatus status;
    @Nullable
    private Instant startedAt;
    @Nullable
    private Instant completedAt;
    private Long revision;

    public static StageStateVO of(StageStub stub, StageState state, long revision) {
        var vo = new StageStateVO();
        vo.setIid(stub.stageIid());
        vo.setStatus(state.status());
        vo.setStartedAt(state.startedAt());
        vo.setCompletedAt(state.completedAt());
        vo.setRevision(revision);
        return vo;
    }

    public static StageStateVO of(@lombok.NonNull StagePO po) {
        var vo = new StageStateVO();
        vo.setIid(po.getStageIid());
        vo.setStatus(po.getStatus());
        vo.setStartedAt(po.getStartedAt());
        vo.setCompletedAt(po.getCompletedAt());
        vo.setRevision(po.getStatusRevision());
        return vo;
    }
}
