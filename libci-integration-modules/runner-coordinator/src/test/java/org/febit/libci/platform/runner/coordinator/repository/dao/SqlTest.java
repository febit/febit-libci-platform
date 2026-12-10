/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository.dao;

import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;

import static org.assertj.core.api.Assertions.assertThat;

class SqlTest {

    private static final DSLContext DSL_CONTEXT = DSL.using(SQLDialect.POSTGRES);
    private static final JobAttemptStub ATTEMPT = new JobAttemptStub(7L, 2, 3, 4);

    @Test
    void attemptConditionMatchesPipelineJobAndAttempt() {
        var sql = DSL_CONTEXT.renderInlined(Sql.attemptCondition(ATTEMPT));

        assertThat(sql).isEqualTo(
                "(\"workflow\".\"job_attempt\".\"pipeline_id\" = 7 and " +
                "\"workflow\".\"job_attempt\".\"job_iid\" = 3 and " +
                "\"workflow\".\"job_attempt\".\"attempt\" = 4)");
    }

    @Test
    void attemptIdOfSelectsIdBySameTriple() {
        var sql = DSL_CONTEXT.renderInlined(Sql.attemptIdOf(ATTEMPT));

        assertThat(sql).isEqualTo(
                "(select \"workflow\".\"job_attempt\".\"id\" from \"workflow\".\"job_attempt\" " +
                "where (\"workflow\".\"job_attempt\".\"pipeline_id\" = 7 and " +
                "\"workflow\".\"job_attempt\".\"job_iid\" = 3 and " +
                "\"workflow\".\"job_attempt\".\"attempt\" = 4))");
    }
}
