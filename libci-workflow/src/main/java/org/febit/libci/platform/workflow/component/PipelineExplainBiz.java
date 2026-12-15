/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component;

import org.springframework.stereotype.Service;

import org.febit.libci.engine.model.spec.PipelineSpec;
import org.febit.libci.platform.workflow.contract.model.PipelinePlanRawVO;
import org.febit.libci.platform.workflow.contract.model.PipelineTriggerParams;
import org.febit.libci.platform.workflow.service.PipelineVarsService;

import lombok.extern.slf4j.Slf4j;

import java.util.Map;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class PipelineExplainBiz {

    private final PipelineVarsService varsService;
    private final PipelineComposer composer;

    public Map<String, Object> explainAsDocument(PipelineTriggerParams form) {
        log.info(
                "[Workflow] Pipeline explain requested mode=document repo={} ref={} entry={}",
                form.gitRepoId(), form.ref(), form.entry()
        );
        return composer.load(varsService.assemble(form)).inlined();
    }

    public PipelineSpec explainAsSpec(PipelineTriggerParams form) {
        log.info(
                "[Workflow] Pipeline explain requested mode=spec repo={} ref={} entry={}",
                form.gitRepoId(), form.ref(), form.entry()
        );
        return composer.assemble(varsService.assemble(form));
    }

    public PipelinePlanRawVO explainAsPlan(PipelineTriggerParams form) {
        log.info(
                "[Workflow] Pipeline explain requested mode=plan repo={} ref={} entry={}",
                form.gitRepoId(), form.ref(), form.entry()
        );
        return PipelinePlanRawVO.of(composer.compose(
                varsService.assemble(form)
        ));
    }
}
