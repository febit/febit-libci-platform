/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.domain.activity.ProjectActivityType;
import org.febit.libci.platform.common.domain.audit.SysAuditType;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.console.assembler.JobAssembler;
import org.febit.libci.platform.console.model.activity.data.JobCanceledData;
import org.febit.libci.platform.console.model.activity.data.JobManualConfirmedData;
import org.febit.libci.platform.console.model.activity.data.JobManualRejectedData;
import org.febit.libci.platform.console.model.activity.data.JobRetriedData;
import org.febit.libci.platform.console.model.audit.data.JobCanceledAuditData;
import org.febit.libci.platform.console.model.audit.data.JobRetriedAuditData;
import org.febit.libci.platform.console.model.job.JobVO;
import org.febit.libci.platform.console.repository.JobRepo;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.jmodel.po.JobPO;
import org.febit.libci.platform.workflow.client.WfJobApi;

import static org.febit.libci.platform.console.EventAssertions.assertActivity;
import static org.febit.libci.platform.console.EventAssertions.captureActivityAfterCommit;
import static org.febit.libci.platform.console.EventAssertions.captureAudit;
import static org.febit.libci.platform.test.mock.GenericMocks.mockResponse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JobManualServiceTest {

    private final WfJobApi workflowApi = mock(WfJobApi.class);
    private final JobRepo jobRepo = mock(JobRepo.class);
    private final JobAssembler jobAssembler = mock(JobAssembler.class);
    private final Activities activities = mock(Activities.class);
    private final Audits audits = mock(Audits.class);
    private final ArchivedGuard guard = mock(ArchivedGuard.class);
    private final JobManualService service =
            new JobManualService(workflowApi, jobRepo, jobAssembler, activities, audits, guard);

    private static JobVO job() {
        var job = new JobVO();
        job.setId(100L);
        job.setProjectId(1L);
        job.setIid(3);
        return job;
    }

    private void givenJob() {
        var po = new JobPO();
        po.setId(100L);
        when(jobRepo.require(100L)).thenReturn(po);
        when(jobAssembler.vo(po)).thenReturn(job());
    }

    private static <T> IResponse<T> response(Class<T> dataType, boolean failed) {
        var response = mockResponse(dataType);
        when(response.isFailed()).thenReturn(failed);
        return response;
    }

    @Test
    void confirmPublishesJobManualConfirmedOnSuccess() {
        givenJob();
        IResponse<Void> result = response(Void.class, false);
        when(workflowApi.manualConfirm(100L, 2)).thenReturn(result);

        service.confirm(100L, 2);

        var event = captureActivityAfterCommit(activities);
        assertActivity(event, ProjectActivityType.JOB_MANUAL_CONFIRMED, 1L, JobManualConfirmedData.class);
    }

    @Test
    void confirmSkipsActivityWhenWorkflowFails() {
        givenJob();
        IResponse<Void> result = response(Void.class, true);
        when(workflowApi.manualConfirm(100L, 2)).thenReturn(result);

        service.confirm(100L, 2);

        verify(activities, never()).publishAfterCommit(any());
    }

    @Test
    void rejectPublishesJobManualRejectedOnSuccess() {
        givenJob();
        IResponse<Void> result = response(Void.class, false);
        when(workflowApi.manualCancel(100L, 2)).thenReturn(result);

        service.reject(100L, 2);

        var event = captureActivityAfterCommit(activities);
        assertActivity(event, ProjectActivityType.JOB_MANUAL_REJECTED, 1L, JobManualRejectedData.class);
    }

    @Test
    void rejectSkipsActivityWhenWorkflowFails() {
        givenJob();
        IResponse<Void> result = response(Void.class, true);
        when(workflowApi.manualCancel(100L, 2)).thenReturn(result);

        service.reject(100L, 2);

        verify(activities, never()).publishAfterCommit(any());
    }

    @Test
    void retryPublishesJobRetriedOnSuccess() {
        givenJob();
        IResponse<JobAttemptStub> result = response(JobAttemptStub.class, false);
        when(workflowApi.retry(100L, 2)).thenReturn(result);

        service.retry(100L, 2);

        var event = captureActivityAfterCommit(activities);
        assertActivity(event, ProjectActivityType.JOB_RETRIED, 1L, JobRetriedData.class);
    }

    @Test
    void retrySkipsActivityWhenWorkflowFails() {
        givenJob();
        IResponse<JobAttemptStub> result = response(JobAttemptStub.class, true);
        when(workflowApi.retry(100L, 2)).thenReturn(result);

        service.retry(100L, 2);

        verify(activities, never()).publishAfterCommit(any());
    }

    @Test
    void cancelPublishesJobCanceledOnSuccess() {
        givenJob();
        IResponse<Void> result = response(Void.class, false);
        when(workflowApi.cancel(100L, 2, "canceled by api")).thenReturn(result);

        service.cancel(100L, 2);

        var event = captureActivityAfterCommit(activities);
        assertActivity(event, ProjectActivityType.JOB_CANCELED, 1L, JobCanceledData.class);
    }

    @Test
    void cancelSkipsActivityWhenWorkflowFails() {
        givenJob();
        IResponse<Void> result = response(Void.class, true);
        when(workflowApi.cancel(100L, 2, "canceled by api")).thenReturn(result);

        service.cancel(100L, 2);

        verify(activities, never()).publishAfterCommit(any());
    }

    @Test
    void adminCancelPublishesSysAuditOnSuccess() {
        givenJob();
        when(workflowApi.cancel(100L, 2, "canceled by api")).thenReturn(IResponse.ok());

        service.adminCancel(100L, 2);

        var audit = captureAudit(audits);
        assertEquals(SysAuditType.JOB_CANCELED, audit.eventType());
        var data = assertInstanceOf(JobCanceledAuditData.class, audit.data());
        assertEquals(Long.valueOf(100L), data.jobId());
        assertEquals(Integer.valueOf(2), data.attempt());
    }

    @Test
    void adminRetryPublishesSysAuditOnSuccess() {
        givenJob();
        when(workflowApi.retry(100L, 2)).thenReturn(IResponse.ok(new JobAttemptStub(1L, 1, 3, 3)));

        service.adminRetry(100L, 2);

        var audit = captureAudit(audits);
        assertEquals(SysAuditType.JOB_RETRIED, audit.eventType());
        var data = assertInstanceOf(JobRetriedAuditData.class, audit.data());
        assertEquals(Long.valueOf(100L), data.jobId());
        assertEquals(Integer.valueOf(2), data.attempt());
    }

    @Test
    void adminRetrySkipsSysAuditWhenWorkflowFails() {
        givenJob();
        IResponse<JobAttemptStub> result = response(JobAttemptStub.class, true);
        when(workflowApi.retry(100L, 2)).thenReturn(result);

        service.adminRetry(100L, 2);

        verify(audits, never()).publish(any());
    }

    @Test
    void adminCancelSkipsSysAuditWhenWorkflowFails() {
        givenJob();
        IResponse<Void> result = response(Void.class, true);
        when(workflowApi.cancel(100L, 2, "canceled by api")).thenReturn(result);

        service.adminCancel(100L, 2);

        verify(audits, never()).publish(any());
    }
}
