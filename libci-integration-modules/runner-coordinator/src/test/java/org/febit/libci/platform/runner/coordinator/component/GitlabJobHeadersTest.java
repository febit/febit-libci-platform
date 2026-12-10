/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.component;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;

import jakarta.servlet.http.HttpServletResponse;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class GitlabJobHeadersTest {

    @Mock
    private HttpServletResponse response;

    @Test
    void addsTheUpdateIntervalWhenConfigured() {
        GitlabJobHeaders.apply(response, 5, JobAttemptStatus.SUCCESS);

        verify(response).addIntHeader("X-GitLab-Trace-Update-Interval", 5);
    }

    @Test
    void omitsTheIntervalWhenNotConfigured() {
        GitlabJobHeaders.apply(response, null, JobAttemptStatus.SUCCESS);

        verify(response, never()).addIntHeader(eq("X-GitLab-Trace-Update-Interval"), anyInt());
    }

    @Test
    void reportsTheStatusHeaderOnlyForLiveAttempts() {
        GitlabJobHeaders.apply(response, null, JobAttemptStatus.CANCELING);

        verify(response).addHeader("Job-Status", "canceling");
    }

    @TableTest("""
            Scenario  | status    | reported
            created   | CREATED   | false
            success   | SUCCESS   | false
            failed    | FAILED    | false
            running   | RUNNING   | true
            canceling | CANCELING | true
            """)
    void reportsOnlyLiveStatuses(JobAttemptStatus status, boolean reported) {
        GitlabJobHeaders.apply(response, null, status);

        if (reported) {
            verify(response).addHeader("Job-Status", status.getValue());
        } else {
            verify(response, never()).addHeader(eq("Job-Status"), any());
        }
    }
}
