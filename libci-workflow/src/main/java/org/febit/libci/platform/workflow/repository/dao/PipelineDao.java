/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.record.PipelineRecord;
import org.febit.libci.platform.jmodel.table.TPipeline;
import org.febit.libci.platform.workflow.contract.state.PipelineState;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

@Repository
public class PipelineDao extends BaseReadWriteDao<TPipeline, PipelinePO, Long, PipelineRecord> {

    private static final List<PipelineStatus> NON_TERMINAL = Arrays.stream(PipelineStatus.values())
            .filter(status -> !status.isTerminal())
            .toList();

    public PipelineDao(Configuration conf) {
        super(conf);
    }

    public int nextIid(Long projectId) {
        var row = dsl().select(T.IID)
                .from(T)
                .where(T.PROJECT_ID.eq(projectId))
                .orderBy(T.IID.desc())
                .limit(1)
                .fetchOne();
        if (row == null) {
            return 1;
        }
        return row.value1() + 1;
    }

    public boolean patch(
            PipelineStub pipe,
            PipelineState state,
            long revision
    ) {
        var status = state.status();
        var now = Instant.now();
        var dsl = dsl().update(T)
                .set(T.STATUS, status)
                .set(T.UPDATED_AT, now)
                .set(T.STATUS_REVISION, revision);

        dsl = switch (status) {
            case CREATED, CANCELING, RETRY_RESETTING -> dsl;
            case RUNNING -> dsl.set(T.STARTED_AT, state.startedAt());
            case SUCCESS, FAILED, CANCELED -> dsl.set(T.COMPLETED_AT, state.completedAt());
        };

        if (state.canceledBy() != null) {
            dsl = dsl.set(T.CANCELED_BY, state.canceledBy());
        }

        return dsl.where(
                        T.ID.eq(pipe.pipelineId()),
                        DSL.or(
                                T.STATUS_REVISION.eq(0L),
                                T.STATUS_REVISION.lessThan(revision)
                        )
                )
                .execute() == 1;
    }

    /**
     * Orphan termination outranks any later replay: a restored etcd tree carries revisions far below
     * this barrier, so {@link #patch} cannot pull the row back to a live status.
     */
    static final long ORPHAN_TERMINAL_REVISION = Long.MAX_VALUE;

    public int cancelOrphan(PipelineStub stub, Instant completedAt) {
        return terminateOrphan(stub, PipelineStatus.CANCELED, null, completedAt);
    }

    public int failOrphan(PipelineStub stub, String failureReason, Instant completedAt) {
        return terminateOrphan(stub, PipelineStatus.FAILED, failureReason, completedAt);
    }

    private int terminateOrphan(
            PipelineStub stub,
            PipelineStatus status,
            @Nullable String failureReason,
            Instant completedAt
    ) {
        var dsl = dsl().update(T)
                .set(T.STATUS, status)
                .set(T.STATUS_REVISION, ORPHAN_TERMINAL_REVISION)
                .set(T.COMPLETED_AT, completedAt)
                .set(T.UPDATED_AT, Instant.now());
        if (failureReason != null) {
            dsl = dsl.set(T.FAILURE_REASON, failureReason);
        }
        return dsl.where(T.ID.eq(stub.pipelineId()))
                .and(T.STATUS.in(NON_TERMINAL))
                .execute();
    }
}
