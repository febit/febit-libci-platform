/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.febit.common.etcd.store.KVRecord;
import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.workflow.contract.state.JobState;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class JobStateRecordTest {

    private static JobStub stub() {
        return JobStub.of(1L, 1, 1);
    }

    private static JobState state(JobAttemptStatus status) {
        return JobState.builder()
                .jobId(1L).stageIid(1).jobIid(1).attempt(3)
                .status(status).retryMax(0)
                .dependencies(List.of()).dependents(List.of())
                .when(RunWhen.ON_SUCCESS).initiatedAt(Instant.EPOCH).build();
    }

    private static JobStateRecord rec(JobAttemptStatus status) {
        return new JobStateRecord(stub(), state(status), 9L);
    }

    @TableTest("""
            Scenario  | status    | expectTerminal | expectScheduled
            running   | RUNNING   | false          | false
            success   | SUCCESS   | true           |
            scheduled | SCHEDULED |                | true
            """)
    void delegatesStatusFlags(JobAttemptStatus status, Boolean expectTerminal, Boolean expectScheduled) {
        var rec = rec(status);
        assertThat(rec.status()).as("status").isEqualTo(status);
        if (expectTerminal != null) {
            assertThat(rec.isTerminal()).as("isTerminal").isEqualTo(expectTerminal);
        }
        if (expectScheduled != null) {
            assertThat(rec.isScheduled()).as("isScheduled").isEqualTo(expectScheduled);
        }
    }

    @Test
    void attempt_wrapsKeyAndAttempt() {
        var attempt = rec(JobAttemptStatus.RUNNING).attempt();
        assertEquals(1L, attempt.pipelineId());
        assertEquals(1, attempt.stageIid());
        assertEquals(1, attempt.jobIid());
        assertEquals(3, attempt.attempt());
    }

    @Test
    void of_keyValueRevision() {
        var r = JobStateRecord.of(stub(), state(JobAttemptStatus.RUNNING), 7L);
        assertEquals(stub(), r.key());
        assertEquals(JobAttemptStatus.RUNNING, r.value().status());
        assertEquals(7L, r.revision());
    }

    @Test
    void of_fromKvRecord() {
        var src = new JobStateRecord(stub(), state(JobAttemptStatus.SUCCESS), 5L);
        assertEquals(src, JobStateRecord.of(
                KVRecord.ofGeneric(src.key(), src.value(), src.revision())
        ));
    }

    @Test
    void of_fromOptional_present() {
        var src = new JobStateRecord(stub(), state(JobAttemptStatus.SUCCESS), 5L);
        assertEquals(src, JobStateRecord.of(Optional.of(
                KVRecord.ofGeneric(src.key(), src.value(), src.revision())
        )));
    }

    @Test
    void of_fromOptional_emptyYieldsNull() {
        assertNull(JobStateRecord.of(Optional.empty()));
    }
}
