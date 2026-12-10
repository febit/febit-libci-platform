/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.domain.audit.SysAuditType;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.console.model.audit.data.PipelineAdvancedData;
import org.febit.libci.platform.console.model.audit.data.PipelineCancelOrphanedAuditData;
import org.febit.libci.platform.console.model.audit.data.PipelineCanceledAuditData;
import org.febit.libci.platform.console.model.audit.data.PipelineRerunAuditData;
import org.febit.libci.platform.console.realtime.RealtimePipelineStateNotifier;
import org.febit.libci.platform.console.repository.PipelinePlanRepo;
import org.febit.libci.platform.console.repository.PipelineRepo;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.workflow.client.WfPipelineApi;

import static org.febit.libci.platform.console.EventAssertions.assertAudit;
import static org.febit.libci.platform.console.EventAssertions.captureAudit;
import static org.febit.libci.platform.test.mock.GenericMocks.mockResponse;
import static org.febit.libci.platform.test.support.BusinessExceptionAssertions.assertBusinessFailure;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PipelineCommandServiceTest {

    private static final long PIPELINE_ID = 7L;
    private static final long PROJECT_ID = 31L;
    private static final long REPO_ID = 9101L;

    @Mock
    private WfPipelineApi workflowApi;
    @Mock
    private RealtimePipelineStateNotifier pipelineStateNotifier;
    @Mock
    private PipelineRepo pipelineRepo;
    @Mock
    private PipelinePlanRepo pipelinePlanRepo;
    @Mock
    private ArchivedGuard guard;
    @Mock
    private Actor actor;
    @Mock
    private Audits audits;

    @InjectMocks
    private PipelineCommandService service;

    private static PipelinePlanPO plan() {
        var po = new PipelinePlanPO();
        po.setGitRepoId(REPO_ID);
        return po;
    }

    @Test
    void rerunChecksProjectThenRepoArchiveBeforeCallingWorkflow() {
        when(pipelineRepo.findProjectIdById(PIPELINE_ID)).thenReturn(PROJECT_ID);
        when(pipelinePlanRepo.requireByPipelineId(PIPELINE_ID)).thenReturn(plan());
        when(workflowApi.rerun(PIPELINE_ID)).thenReturn(IResponse.ok(PipelineStub.of(9L)));

        service.rerun(PIPELINE_ID);

        InOrder order = inOrder(pipelineRepo, guard, pipelinePlanRepo, workflowApi);
        order.verify(pipelineRepo).findProjectIdById(PIPELINE_ID);
        order.verify(guard).requireProjectActive(PROJECT_ID);
        order.verify(pipelinePlanRepo).requireByPipelineId(PIPELINE_ID);
        order.verify(guard).requireRepoActive(REPO_ID);
        order.verify(workflowApi).rerun(PIPELINE_ID);
    }

    @Test
    void rerunDoesNotReachWorkflowWhenProjectIsArchived() {
        when(pipelineRepo.findProjectIdById(PIPELINE_ID)).thenReturn(PROJECT_ID);
        doThrow(ConsoleErrors.CONSOLE_PROJECT_ARCHIVED.exception("archived"))
                .when(guard).requireProjectActive(PROJECT_ID);

        assertThrows(BusinessException.class, () -> service.rerun(PIPELINE_ID));
        verifyNoInteractions(workflowApi);
    }

    @Test
    void rerunDoesNotReachWorkflowWhenRepoIsArchived() {
        when(pipelineRepo.findProjectIdById(PIPELINE_ID)).thenReturn(PROJECT_ID);
        when(pipelinePlanRepo.requireByPipelineId(PIPELINE_ID)).thenReturn(plan());
        doThrow(ConsoleErrors.CONSOLE_REPO_ARCHIVED.exception("archived"))
                .when(guard).requireRepoActive(REPO_ID);

        assertBusinessFailure(ConsoleErrors.CONSOLE_REPO_ARCHIVED.name(), () -> service.rerun(PIPELINE_ID));
        verifyNoInteractions(workflowApi);
    }

    @Test
    void cancelDoesNotReachWorkflowWhenProjectIsArchived() {
        when(pipelineRepo.findProjectIdById(PIPELINE_ID)).thenReturn(PROJECT_ID);
        doThrow(ConsoleErrors.CONSOLE_PROJECT_ARCHIVED.exception("archived"))
                .when(guard).requireProjectActive(PROJECT_ID);

        assertThrows(BusinessException.class, () -> service.cancel(PIPELINE_ID));
        verifyNoInteractions(workflowApi);
    }

    @Test
    void advanceDoesNotReachWorkflowWhenRepoIsArchived() {
        when(pipelineRepo.findProjectIdById(PIPELINE_ID)).thenReturn(PROJECT_ID);
        when(pipelinePlanRepo.requireByPipelineId(PIPELINE_ID)).thenReturn(plan());
        doThrow(ConsoleErrors.CONSOLE_REPO_ARCHIVED.exception("archived"))
                .when(guard).requireRepoActive(REPO_ID);

        assertThrows(BusinessException.class, () -> service.advance(PIPELINE_ID));
        verifyNoInteractions(workflowApi);
    }

    @Test
    void advancePublishesAuditOnSuccess() {
        when(pipelineRepo.findProjectIdById(PIPELINE_ID)).thenReturn(PROJECT_ID);
        when(pipelinePlanRepo.requireByPipelineId(PIPELINE_ID)).thenReturn(plan());
        when(workflowApi.advance(PIPELINE_ID)).thenReturn(IResponse.ok());

        service.advance(PIPELINE_ID);

        var audit = captureAudit(audits);
        assertAudit(audit, SysAuditType.PIPELINE_ADVANCED, PipelineAdvancedData.class);
    }

    @Test
    void advanceSkipsAuditWhenWorkflowFails() {
        when(pipelineRepo.findProjectIdById(PIPELINE_ID)).thenReturn(PROJECT_ID);
        when(pipelinePlanRepo.requireByPipelineId(PIPELINE_ID)).thenReturn(plan());
        when(workflowApi.advance(PIPELINE_ID)).thenReturn(mockResponse(Void.class));

        service.advance(PIPELINE_ID);

        verify(audits, never()).publish(any());
    }

    @Test
    void adminCancelPublishesAuditOnSuccess() {
        when(pipelineRepo.findProjectIdById(PIPELINE_ID)).thenReturn(PROJECT_ID);
        when(pipelinePlanRepo.requireByPipelineId(PIPELINE_ID)).thenReturn(plan());
        when(workflowApi.cancel(PIPELINE_ID)).thenReturn(IResponse.ok());

        service.adminCancel(PIPELINE_ID);

        var audit = captureAudit(audits);
        assertAudit(audit, SysAuditType.PIPELINE_CANCELED, PipelineCanceledAuditData.class);
    }

    @Test
    void adminCancelSkipsAuditWhenWorkflowFails() {
        when(pipelineRepo.findProjectIdById(PIPELINE_ID)).thenReturn(PROJECT_ID);
        when(pipelinePlanRepo.requireByPipelineId(PIPELINE_ID)).thenReturn(plan());
        when(workflowApi.cancel(PIPELINE_ID)).thenReturn(mockResponse(Void.class));

        service.adminCancel(PIPELINE_ID);

        verify(audits, never()).publish(any());
    }

    @Test
    void adminRerunPublishesAuditOnSuccess() {
        when(pipelineRepo.findProjectIdById(PIPELINE_ID)).thenReturn(PROJECT_ID);
        when(pipelinePlanRepo.requireByPipelineId(PIPELINE_ID)).thenReturn(plan());
        when(workflowApi.rerun(PIPELINE_ID)).thenReturn(IResponse.ok(PipelineStub.of(9L)));

        service.adminRerun(PIPELINE_ID);

        var audit = captureAudit(audits);
        assertAudit(audit, SysAuditType.PIPELINE_RERUN, PipelineRerunAuditData.class);
    }

    @Test
    void adminRerunSkipsAuditWhenWorkflowFails() {
        when(pipelineRepo.findProjectIdById(PIPELINE_ID)).thenReturn(PROJECT_ID);
        when(pipelinePlanRepo.requireByPipelineId(PIPELINE_ID)).thenReturn(plan());
        when(workflowApi.rerun(PIPELINE_ID)).thenReturn(mockResponse(PipelineStub.class));

        service.adminRerun(PIPELINE_ID);

        verify(audits, never()).publish(any());
    }

    @Test
    void adminCancelOrphanPublishesAuditOnSuccess() {
        when(pipelineRepo.findProjectIdById(PIPELINE_ID)).thenReturn(PROJECT_ID);
        when(pipelinePlanRepo.requireByPipelineId(PIPELINE_ID)).thenReturn(plan());
        when(workflowApi.cancelOrphan(PIPELINE_ID)).thenReturn(IResponse.ok());

        service.adminCancelOrphan(PIPELINE_ID);

        var audit = captureAudit(audits);
        assertAudit(audit, SysAuditType.PIPELINE_CANCEL_ORPHANED, PipelineCancelOrphanedAuditData.class);
    }

    @Test
    void adminCancelOrphanSkipsAuditWhenWorkflowFails() {
        when(pipelineRepo.findProjectIdById(PIPELINE_ID)).thenReturn(PROJECT_ID);
        when(pipelinePlanRepo.requireByPipelineId(PIPELINE_ID)).thenReturn(plan());
        when(workflowApi.cancelOrphan(PIPELINE_ID)).thenReturn(mockResponse(Void.class));

        service.adminCancelOrphan(PIPELINE_ID);

        verify(audits, never()).publish(any());
    }

}
