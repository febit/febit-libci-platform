/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.StagePO;
import org.febit.libci.platform.jmodel.record.StageRecord;
import org.febit.libci.platform.jmodel.table.TStage;
import org.febit.libci.platform.workflow.contract.state.StageState;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public class StageDao extends BaseReadWriteDao<TStage, StagePO, UUID, StageRecord> {

    public StageDao(Configuration conf) {
        super(conf);
    }

    public List<StagePO> listBy(PipelineStub pipe) {
        return listBy(
                T.PIPELINE_ID.eq(pipe.pipelineId())
        );
    }

    public int cancelUnfinished(PipelineStub pipe, Instant completedAt) {
        return terminateUnfinished(pipe, StageStatus.CANCELED, completedAt);
    }

    public int failUnfinished(PipelineStub pipe, Instant completedAt) {
        return terminateUnfinished(pipe, StageStatus.FAILED, completedAt);
    }

    private int terminateUnfinished(PipelineStub pipe, StageStatus status, Instant completedAt) {
        return dsl().update(T)
                .set(T.STATUS, status)
                .set(T.STATUS_REVISION, PipelineDao.ORPHAN_TERMINAL_REVISION)
                .set(T.COMPLETED_AT, completedAt)
                .set(T.UPDATED_AT, Instant.now())
                .where(T.PIPELINE_ID.eq(pipe.pipelineId()))
                .and(T.STATUS.in(StageStatus.RUNNING, StageStatus.CANCELING))
                .execute();
    }

    public int skipNotStarted(PipelineStub pipe, Instant completedAt) {
        return dsl().update(T)
                .set(T.STATUS, StageStatus.SKIPPED)
                .set(T.STATUS_REVISION, PipelineDao.ORPHAN_TERMINAL_REVISION)
                .set(T.COMPLETED_AT, completedAt)
                .set(T.UPDATED_AT, Instant.now())
                .where(T.PIPELINE_ID.eq(pipe.pipelineId()))
                .and(T.STATUS.eq(StageStatus.WAITING))
                .execute();
    }

    public boolean patch(
            StageStub stub,
            StageState state,
            long revision
    ) {
        var now = Instant.now();
        var dsl = dsl().update(T)
                .set(T.STATUS, state.status())
                .set(T.UPDATED_AT, now)
                .set(T.STATUS_REVISION, revision);

        // Timestamps come from the etcd record: replaying a patch must not move them to now.
        var startedAt = state.startedAt();
        var completedAt = state.completedAt();
        dsl = switch (state.status()) {
            case WAITING -> dsl;
            case RUNNING, CANCELING -> startedAt == null ? dsl : dsl.set(T.STARTED_AT, startedAt);
            case SUCCESS, FAILED, CANCELED, SKIPPED -> completedAt == null ? dsl : dsl.set(T.COMPLETED_AT, completedAt);
        };

        return dsl.where(
                        T.PIPELINE_ID.eq(stub.pipelineId()),
                        T.STAGE_IID.eq(stub.stageIid()),
                        DSL.or(
                                T.STATUS_REVISION.eq(0L),
                                T.STATUS_REVISION.lessThan(revision)
                        )
                )
                .execute() == 1;
    }
}
