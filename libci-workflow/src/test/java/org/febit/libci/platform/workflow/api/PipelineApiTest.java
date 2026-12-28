/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.api;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.engine.model.spec.PipelineSpec;
import org.febit.libci.platform.common.domain.pipeline.PipelineSource;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.model.PipelinePlanRawVO;
import org.febit.libci.platform.workflow.contract.model.PipelineTriggerParams;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.lifecycle.Lifecycle;
import org.febit.libci.platform.workflow.lifecycle.PipelineLifecycle;
import org.febit.libci.platform.workflow.service.PipelineExplainBiz;
import org.febit.libci.platform.workflow.service.PipelineTrigger;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.PipelineStore;
import org.febit.libci.platform.workflow.store.StageStore;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PipelineApiTest {

    private static final long PIPELINE_ID = 10L;

    @Mock
    private PipelineTrigger trigger;
    @Mock
    private PipelineExplainBiz explainBiz;
    @Mock
    private Lifecycle<PipelineState, StageState, JobState> lifecycle;
    @Mock
    private PipelineLifecycle<PipelineState, StageState, JobState> pipelineLifecycle;
    @Mock
    private PipelineStore pipelineStore;
    @Mock
    private StageStore stageStore;
    @Mock
    private JobStore jobStore;
    @Mock
    private PipelineSpec spec;
    @Mock
    private PipelinePlanRawVO plan;

    @BeforeEach
    void setUp() {
        lenient().when(lifecycle.pipeline()).thenReturn(pipelineLifecycle);
    }

    @InjectMocks
    private PipelineApi api;

    private static PipelineTriggerParams form() {
        return PipelineTriggerParams.builder()
                .gitRepoId(9999L)
                .ref("refs/heads/main")
                .source(PipelineSource.API)
                .build();
    }

    @Test
    void triggerDelegatesToPipelineTrigger() {
        var params = form();
        var stub = PipelineStub.of(PIPELINE_ID);
        when(trigger.trigger(params)).thenReturn(IResponse.ok(stub));

        var result = api.trigger(params);

        assertTrue(result.isSuccess());
        verify(trigger).trigger(params);
    }

    @Test
    void explainAsDocumentDelegatesToBiz() {
        var params = form();
        var data = Map.<String, Object>of("name", "demo");
        when(explainBiz.explainAsDocument(params)).thenReturn(data);

        var result = api.explainAsDocument(params);

        assertTrue(result.isSuccess());
        assertEquals(data, result.getData());
        verify(explainBiz).explainAsDocument(params);
    }

    @Test
    void explainDelegatesToBiz() {
        var params = form();
        when(explainBiz.explainAsSpec(params)).thenReturn(spec);

        var result = api.explainAsSpec(params);

        assertTrue(result.isSuccess());
        assertEquals(spec, result.getData());
        verify(explainBiz).explainAsSpec(params);
    }

    @Test
    void explainAsPlanDelegatesToBiz() {
        var params = form();
        when(explainBiz.explainAsPlan(params)).thenReturn(plan);

        var result = api.explainAsPlan(params);

        assertTrue(result.isSuccess());
        assertEquals(plan, result.getData());
        verify(explainBiz).explainAsPlan(params);
    }

    @Test
    void cancelDelegatesToLifecycleCancel() {
        var stub = PipelineStub.of(PIPELINE_ID);
        when(pipelineLifecycle.cancel(stub)).thenReturn(LifecycleResult.ok());

        var result = api.cancel(PIPELINE_ID);

        assertTrue(result.isSuccess());
        verify(pipelineLifecycle).cancel(stub);
        verify(pipelineLifecycle, never()).advance(stub);
    }

    @Test
    void advanceDelegatesToLifecycleAdvance() {
        var stub = PipelineStub.of(PIPELINE_ID);
        when(pipelineLifecycle.advance(stub)).thenReturn(LifecycleResult.ok(mock(PipelineState.class)));

        var result = api.advance(PIPELINE_ID);

        assertTrue(result.isSuccess());
        verify(pipelineLifecycle).advance(stub);
        verify(pipelineLifecycle, never()).cancel(stub);
    }
}
