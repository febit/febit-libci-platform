/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.guard;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class JobStuckSnapshotTest {

    private static JobStub stub() {
        return JobStub.of(1L, 1, 1);
    }

    private static JobState state(JobAttemptStatus status) {
        return JobState.builder()
                .jobId(1L).stageIid(1).jobIid(1).attempt(1)
                .status(status).retryMax(0)
                .dependencies(List.of()).dependents(List.of())
                .when(RunWhen.ON_SUCCESS).initiatedAt(Instant.EPOCH).build();
    }

    private static Message msg(String json) {
        return new Message(json.getBytes(StandardCharsets.UTF_8), new MessageProperties());
    }

    @Test
    void from_emptyBodyYieldsNull() {
        assertNull(JobStuckSnapshot.from(msg("")));
    }

    @Test
    void from_malformedJsonYieldsNull() {
        assertNull(JobStuckSnapshot.from(msg("{not json")));
    }

    @Test
    void from_validJson_roundTrips() {
        var snap = new JobStuckSnapshot(stub(), JobAttemptStatus.RUNNING, 7L);
        assertEquals(snap, JobStuckSnapshot.from(msg(snap.jsonify())));
    }

    @TableTest("""
            Scenario                 | recStatus | recRevision | expectMatch
            same status and revision | RUNNING   | 7           | true
            null record              |           |             | false
            status mismatch          | SUCCESS   | 7           | false
            revision mismatch        | RUNNING   | 8           | false
            """)
    void matches(JobAttemptStatus recStatus, Long recRevision, boolean expectMatch) {
        var snap = new JobStuckSnapshot(stub(), JobAttemptStatus.RUNNING, 7L);
        JobStateRecord rec = recStatus == null
                ? null
                : JobStateRecord.of(stub(), state(recStatus), recRevision);
        assertThat(snap.match(rec))
                .as("recStatus=%s recRevision=%s", recStatus, recRevision)
                .isEqualTo(expectMatch);
    }
}
