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
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.pipeline.PipelineSource;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.console.model.pipeline.PipelineTriggerForm;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.ProjectRepo;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.workflow.client.WfPipelineApi;
import org.febit.libci.platform.workflow.contract.model.PipelineTriggerParams;

import java.util.Map;

import static org.febit.libci.platform.test.support.BusinessExceptionAssertions.assertBusinessFailure;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PipelineTriggerBizTest {

    private static final Long REPO_ID = 9101L;
    private static final String SHA = "0123456789abcdef0123456789abcdef01234567";

    @Mock
    private WfPipelineApi workflowApi;

    @Mock
    private GitRepoRepo gitRepoRepo;

    @Mock
    private ProjectRepo projectRepo;

    @Mock
    private Actor actor;

    @InjectMocks
    private PipelineTriggerBiz service;

    private static PipelineTriggerForm form() {
        var form = new PipelineTriggerForm();
        form.setGitRepoId(REPO_ID);
        form.setRef("refs/heads/main");
        form.setEntry("ci/main.yaml");
        form.setVarNamespace("staging");
        form.setCommitSha(SHA);
        form.setVariables(Map.of("MY_VAR", "value"));
        return form;
    }

    private PipelineTriggerParams capturedParams() {
        var captor = ArgumentCaptor.forClass(PipelineTriggerParams.class);
        verify(workflowApi).trigger(captor.capture());
        return captor.getValue();
    }

    @Test
    void triggerChecksProjectThenRepoArchiveBeforeCallingWorkflow() {
        when(gitRepoRepo.findProjectIdById(REPO_ID)).thenReturn(31L);
        when(workflowApi.trigger(any())).thenReturn(IResponse.ok(PipelineStub.of(7L)));

        service.trigger(form());

        var order = inOrder(gitRepoRepo, projectRepo, workflowApi);
        order.verify(gitRepoRepo).findProjectIdById(REPO_ID);
        order.verify(projectRepo).requireNotArchived(31L);
        order.verify(gitRepoRepo).requireNotArchived(REPO_ID);
        order.verify(workflowApi).trigger(any());
    }

    @Test
    void triggerDoesNotReachWorkflowWhenProjectIsArchived() {
        when(gitRepoRepo.findProjectIdById(REPO_ID)).thenReturn(31L);
        doThrow(ConsoleErrors.CONSOLE_PROJECT_ARCHIVED.exception("archived"))
                .when(projectRepo).requireNotArchived(31L);

        assertThrows(BusinessException.class, () -> service.trigger(form()));
        verifyNoInteractions(workflowApi);
    }

    @Test
    void triggerDoesNotReachWorkflowWhenRepoIsArchived() {
        when(gitRepoRepo.findProjectIdById(REPO_ID)).thenReturn(31L);
        doThrow(ConsoleErrors.CONSOLE_REPO_ARCHIVED.exception("archived"))
                .when(gitRepoRepo).requireNotArchived(REPO_ID);

        assertBusinessFailure(ConsoleErrors.CONSOLE_REPO_ARCHIVED.name(), () -> service.trigger(form()));
        verifyNoInteractions(workflowApi);
    }

    @Test
    void trigger_mapsFormAndForcesApiSource() {
        when(workflowApi.trigger(any())).thenReturn(IResponse.ok(PipelineStub.of(7L)));

        var response = service.trigger(form());

        assertEquals(7L, response.getData().pipelineId());
        var params = capturedParams();
        assertEquals(PipelineSource.API, params.source());
        assertEquals(REPO_ID, params.gitRepoId());
        assertEquals("refs/heads/main", params.ref());
        assertEquals("ci/main.yaml", params.entry());
        assertEquals("staging", params.varNamespace());
        assertEquals(SHA, params.commitSha());
        assertEquals(Map.of("MY_VAR", "value"), params.variables());
    }

    @Test
    void explainAsDocument_delegatesWithSameParams() {
        when(workflowApi.explainAsDocument(any())).thenReturn(IResponse.ok(Map.of()));

        assertFalse(service.explainAsDocument(form()).isFailed());
        verify(workflowApi).explainAsDocument(argThat(p -> p.source() == PipelineSource.API));
    }

    @Test
    void compile_delegatesWithSameParams() {
        when(workflowApi.explainAsSpec(any())).thenReturn(IResponse.ok());

        service.explainAsSpec(form());

        verify(workflowApi).explainAsSpec(argThat(p -> REPO_ID.equals(p.gitRepoId())));
    }

    @Test
    void plan_delegatesWithSameParams() {
        when(workflowApi.explainAsPlan(any())).thenReturn(IResponse.ok());

        service.explainAsPlan(form());

        verify(workflowApi).explainAsPlan(argThat(p -> "refs/heads/main".equals(p.ref())));
    }
}
