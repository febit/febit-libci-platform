/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.lang.protocol.IResponse;
import org.springframework.stereotype.Service;

import org.febit.libci.engine.model.spec.PipelineSpec;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.operation.Actors;
import org.febit.libci.platform.common.domain.pipeline.PipelineSource;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.console.model.pipeline.PipelineTriggerForm;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.ProjectRepo;
import org.febit.libci.platform.workflow.client.WfPipelineApi;
import org.febit.libci.platform.workflow.contract.model.PipelinePlanRawVO;
import org.febit.libci.platform.workflow.contract.model.PipelineTriggerParams;

import java.util.Map;

@Service
@lombok.RequiredArgsConstructor
public class PipelineTriggerBiz {

    private final WfPipelineApi workflowApi;
    private final GitRepoRepo gitRepoRepo;
    private final ProjectRepo projectRepo;
    private final Actor actor;

    private static PipelineTriggerParams toParams(PipelineTriggerForm form) {
        return PipelineTriggerParams.builder()
                .source(PipelineSource.API)
                .gitRepoId(form.getGitRepoId())
                .ref(form.getRef())
                .entry(form.getEntry())
                .variables(form.getVariables())
                .varNamespace(form.getVarNamespace())
                .commitSha(form.getCommitSha())
                .build();
    }

    public IResponse<Map<String, Object>> explainAsDocument(PipelineTriggerForm form) {
        return Actors.scope(actor.unwrap(), () -> workflowApi.explainAsDocument(toParams(form)));
    }

    public IResponse<PipelineSpec> explainAsSpec(PipelineTriggerForm form) {
        return Actors.scope(actor.unwrap(), () -> workflowApi.explainAsSpec(toParams(form)));
    }

    public IResponse<PipelinePlanRawVO> explainAsPlan(PipelineTriggerForm form) {
        return Actors.scope(actor.unwrap(), () -> workflowApi.explainAsPlan(toParams(form)));
    }

    public IResponse<PipelineStub> trigger(PipelineTriggerForm form) {
        projectRepo.requireNotArchived(gitRepoRepo.findProjectIdById(form.getGitRepoId()));
        gitRepoRepo.requireNotArchived(form.getGitRepoId());
        return Actors.scope(actor.unwrap(), () -> workflowApi.trigger(toParams(form)));
    }
}
