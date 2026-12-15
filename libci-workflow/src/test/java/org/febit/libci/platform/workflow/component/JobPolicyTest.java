/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.workflow.contract.model.JobReport;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;

class JobPolicyTest {

    private static JobReport report(int attempt, JobAttemptStatus status, Integer exitCode, String reason) {
        var stub = new JobAttemptStub(1L, 1, 1, attempt);
        return JobReport.builder()
                .stub(stub)
                .status(status)
                .completedAt(Instant.EPOCH)
                .exitCode(exitCode)
                .failureReason(reason)
                .build();
    }

    private static JobAttrs attrs() {
        return new JobAttrs();
    }

    private static List<Integer> parseInts(String csv) {
        if (csv == null || csv.isBlank())
            return null;
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .map(Integer::valueOf)
                .toList();
    }

    private static List<JobSpec.RetryWhen> parseRetryWhen(String csv) {
        if (csv == null || csv.isBlank())
            return null;
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .map(JobSpec.RetryWhen::valueOf)
                .toList();
    }

    @Nested
    class IsAllowableFailure {

        @Test
        void falseWhenAttrsNull() {
            assertFalse(JobPolicy.isAllowableFailure(null, 1));
        }

        @TableTest("""
                Scenario                           | allowFailure | allowExitCodes | exitCode | expectAllowable
                allow flag off                     | false        |                | 1        | false
                allow with no exit codes           | true         |                | 1        | true
                exit code matches                  | true         | 1,2            | 2        | true
                exit code not matched              | true         | 1,2            | 3        | false
                null exit code with required codes | true         | 1              |          | false
                """)
        void isAllowableFailure(boolean allowFailure, String allowExitCodes, Integer exitCode, boolean expectAllowable) {
            var a = attrs();
            if (allowFailure) {
                a.setAllowFailure(true);
            }
            if (allowExitCodes != null && !allowExitCodes.isBlank()) {
                a.setAllowExitCodes(parseInts(allowExitCodes));
            }
            assertThat(JobPolicy.isAllowableFailure(a, exitCode))
                    .as("allowFailure=%s codes=%s code=%s", allowFailure, allowExitCodes, exitCode)
                    .isEqualTo(expectAllowable);
        }
    }

    @Nested
    class ShouldRetry {

        @TableTest("""
                Scenario                  | attempt | status  | exitCode | reason         | retryExitCodes | retryWhen      | allowFailure | expectRetry
                not failed                | 1       | SUCCESS | 0        |                |                |                | false        | false
                attempt exceeds max       | 3       | FAILED  | 1        |                |                |                | false        | false
                failure allowed           | 1       | FAILED  | 1        |                |                |                | true         | false
                default retry             | 1       | FAILED  | 1        | boom           |                |                | false        | true
                retry exit code matches   | 1       | FAILED  | 42       | boom           | 42             |                | false        | true
                retry exit code unmatched | 1       | FAILED  | 7        | boom           | 42             |                | false        | false
                null exit code skips      | 1       | FAILED  |          | boom           | 42             |                | false        | false
                retry when by value       | 1       | FAILED  | 1        | script_failure |                | SCRIPT_FAILURE | false        | true
                retry when mismatch       | 1       | FAILED  | 1        | other          |                | SCRIPT_FAILURE | false        | false
                retry when always         | 1       | FAILED  | 1        | anything       |                | ALWAYS         | false        | true
                """)
        void shouldRetry(int attempt, JobAttemptStatus status, Integer exitCode, String reason,
                         String retryExitCodes, String retryWhen, boolean allowFailure, boolean expectRetry) {
            var a = attrs();
            a.setRetryMax(2);
            if (retryExitCodes != null && !retryExitCodes.isBlank())
                a.setRetryExitCodes(parseInts(retryExitCodes));
            if (retryWhen != null && !retryWhen.isBlank())
                a.setRetryWhen(parseRetryWhen(retryWhen));
            assertThat(JobPolicy.shouldRetry(report(attempt, status, exitCode, reason), a, allowFailure))
                    .as("attempt=%s status=%s code=%s when=%s allow=%s", attempt, status, exitCode, retryWhen, allowFailure)
                    .isEqualTo(expectRetry);
        }
    }
}
