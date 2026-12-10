/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository.dao;

import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.impl.DSL;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.jmodel.table.TJobAttempt;

import lombok.experimental.UtilityClass;

import java.util.UUID;

@UtilityClass
class Sql {

    public static Field<UUID> attemptIdOf(JobAttemptStub attempt) {
        var t = TJobAttempt.JOB_ATTEMPT;
        return DSL.field(DSL.select(t.ID)
                .from(t)
                .where(attemptCondition(attempt))
        );
    }

    public static Condition attemptCondition(JobAttemptStub attempt) {
        var t = TJobAttempt.JOB_ATTEMPT;
        return DSL.and(
                t.PIPELINE_ID.eq(attempt.pipelineId()),
                t.JOB_IID.eq(attempt.jobIid()),
                t.ATTEMPT.eq(attempt.attempt())
        );
    }
}
