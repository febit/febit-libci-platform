/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.junit.jupiter.api.Test;

import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class RelationStateTest {

    @Test
    void undeterminedHasNoStatus() {
        var r = RelationState.undetermined();
        assertThat(r.depStatus()).isNull();
        assertThat(r.updatedAt()).isNotNull();
    }

    @Test
    void isSatisfiedFollowsDependencyOutcome() {
        var required = new JobRelation(3, 2, false, false);
        var optional = new JobRelation(3, 2, true, false);

        assertThat(RelationState.undetermined().isSatisfied(required)).isFalse();

        var success = new RelationState(JobAttemptStatus.SUCCESS, Instant.now(), Instant.now());
        assertThat(success.isSatisfied(required)).isTrue();
        assertThat(success.isSatisfied(optional)).isTrue();

        for (var s : new JobAttemptStatus[] {
                JobAttemptStatus.FAILED, JobAttemptStatus.CANCELED, JobAttemptStatus.SKIPPED}) {
            var st = new RelationState(s, Instant.now(), Instant.now());
            assertThat(st.isSatisfied(required)).isFalse();
            assertThat(st.isSatisfied(optional)).isTrue();
        }

        for (var s : new JobAttemptStatus[] {
                JobAttemptStatus.CREATED, JobAttemptStatus.RUNNING, JobAttemptStatus.CANCELING}) {
            var st = new RelationState(s, Instant.now(), Instant.now());
            assertThat(st.isSatisfied(required)).isFalse();
            assertThat(st.isSatisfied(optional)).isFalse();
        }
    }
}
