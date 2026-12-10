/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.core.Profile;
import org.febit.libci.core.ProfileDocument;
import org.febit.libci.core.VarsHeap;
import org.febit.libci.platform.common.domain.pipeline.PipelineSource;
import org.febit.libci.platform.workflow.contract.model.PipelineTriggerParams;
import org.febit.libci.platform.workflow.service.PipelineVarsService;
import org.febit.libci.runtime.plan.PipelinePlan;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PipelineExplainBizTest {

    private static final PipelineTriggerParams FORM = PipelineTriggerParams.builder()
            .gitRepoId(9999L)
            .ref("refs/heads/main")
            .source(PipelineSource.API)
            .build();

    @Mock
    private PipelineVarsService varsService;
    @Mock
    private ProfileComposer composer;
    @Mock
    private VarsHeap<?> vars;
    @Mock
    private ProfileDocument document;
    @Mock
    private Profile profile;
    @Mock
    private PipelinePlan plan;

    @InjectMocks
    private PipelineExplainBiz biz;

    @Test
    void explainAsDocumentAssemblesThenLoads() {
        doReturn(vars).when(varsService).assemble(FORM);
        when(composer.load(vars)).thenReturn(document);
        var data = Map.<String, Object>of("name", "demo");
        when(document.resolved()).thenReturn(data);

        assertThat(biz.explainAsDocument(FORM)).isSameAs(data);

        verify(varsService).assemble(FORM);
        verify(composer).load(vars);
    }

    @Test
    void explainAssemblesThenCompiles() {
        doReturn(vars).when(varsService).assemble(FORM);
        when(composer.compile(vars)).thenReturn(profile);

        assertThat(biz.explain(FORM)).isSameAs(profile);

        verify(varsService).assemble(FORM);
        verify(composer).compile(vars);
    }

    @Test
    void explainAsPlanAssemblesThenComposes() {
        doReturn(vars).when(varsService).assemble(FORM);
        when(composer.compose(vars)).thenReturn(plan);
        when(plan.stages()).thenReturn(List.of());
        when(plan.jobs()).thenReturn(List.of());
        when(plan.relations()).thenReturn(List.of());

        var vo = biz.explainAsPlan(FORM);

        assertThat(vo.getStages()).isEmpty();
        verify(varsService).assemble(FORM);
        verify(composer).compose(vars);
    }
}
