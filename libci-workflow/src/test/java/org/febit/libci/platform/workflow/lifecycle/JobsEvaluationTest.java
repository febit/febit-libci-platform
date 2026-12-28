/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.Result;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JobsEvaluationTest {

    private static void check(Boolean expected, boolean actual, String field) {
        if (expected != null) {
            assertThat(actual).as(field).isEqualTo(expected);
        }
    }

    private static List<JobStateRecord> parseJobs(String statuses, boolean retry) {
        if (statuses == null || statuses.isBlank()) {
            return List.of();
        }
        return Arrays.stream(statuses.split(","))
                .map(String::trim)
                .map(status -> rec(job(JobAttemptStatus.valueOf(status), retry)))
                .toList();
    }

    private static JobState job(JobAttemptStatus status, boolean retry) {
        return JobState.builder()
                .jobId(1L).stageIid(1).jobIid(1).attempt(1)
                .status(status).retryMax(0)
                .dependencies(List.of()).dependents(List.of())
                .when(RunWhen.ON_SUCCESS)
                .initiatedAt(Instant.EPOCH)
                .result(retry ? Result.builder().shouldRetry(true).build() : null)
                .build();
    }

    private static JobStateRecord rec(JobState state) {
        return JobStateRecord.of(JobStub.of(1L, 1, 1), state, 1L);
    }

    @TableTest("""
            Scenario            | jobStatuses       | shouldRetry | expectEmpty | expectAllFinal | expectAllTerminal | expectAllCreated | expectNonTerminal | expectCriticalFailure | expectCanceled | expectCanceling | expectSkipped | expectFate
            empty set           |                   |             | true        | true           | true              | false            | 0                 |                       |                |                 |               | FINE
            all success         | SUCCESS           |             |             | true           | true              | false            | 0                 | false                 |                |                 |               | FINE
            critical failure    | FAILED            |             |             | true           | true              | false            | 0                 | true                  |                |                 |               | FAIL
            retryable failure   | FAILED            | true        |             | false          | true              | false            | 0                 | false                 |                |                 |               | FINE
            canceled            | CANCELED          |             |             |                | true              | false            | 0                 |                       | true           |                 |               | FAIL
            skipped             | SKIPPED           |             |             | true           | true              | false            | 0                 |                       |                |                 | true          | FINE
            created             | CREATED           |             |             | false          | false             | true             | 1                 |                       |                |                 |               | FINE
            created + success   | CREATED,SUCCESS   |             |             | false          | false             | false            | 1                 |                       |                |                 |               | FINE
            canceling           | CANCELING         |             |             | false          | false             | false            | 1                 |                       |                | true            |               | FINE
            running             | RUNNING           |             |             | false          | false             | false            | 1                 |                       |                |                 |               | FINE
            success + canceling | SUCCESS,CANCELING |             |             | false          | false             | false            | 1                 |                       |                | true            |               | FINE
            """)
    void of_evaluatesFateAndFlags(String jobStatuses, Boolean shouldRetry,
                               Boolean expectEmpty, Boolean expectAllFinal, Boolean expectAllTerminal,
                               Boolean expectAllCreated, Integer expectNonTerminal,
                               Boolean expectCriticalFailure, Boolean expectCanceled, Boolean expectCanceling,
                               Boolean expectSkipped, StageFate expectFate) {
        var e = JobsEvaluation.of(parseJobs(jobStatuses, Boolean.TRUE.equals(shouldRetry)));
        check(expectEmpty, e.isEmpty(), "isEmpty");
        check(expectAllFinal, e.allSettled(), "allSettled");
        check(expectAllTerminal, e.allTerminal(), "allTerminal");
        check(expectAllCreated, e.allCreated(), "allCreated");
        if (expectNonTerminal != null) {
            assertThat(e.nonTerminalCount()).as("nonTerminalCount").isEqualTo(expectNonTerminal);
        }
        check(expectCriticalFailure, e.hasCriticalFailure(), "hasCriticalFailure");
        check(expectCanceled, e.hasCanceled(), "hasCanceled");
        check(expectCanceling, e.hasCanceling(), "hasCanceling");
        check(expectSkipped, e.hasSkipped(), "hasSkipped");
        if (expectFate != null) {
            assertThat(e.toFate()).as("fate").isEqualTo(expectFate);
        }
    }

    @Test
    void allSkipped_requiresEveryJobSkipped() {
        assertThat(JobsEvaluation.of(List.of()).allSkipped()).isFalse();
        assertThat(JobsEvaluation.of(parseJobs("SKIPPED,SKIPPED", false)).allSkipped()).isTrue();
        assertThat(JobsEvaluation.of(parseJobs("SKIPPED,SUCCESS", false)).allSkipped()).isFalse();
    }
}
