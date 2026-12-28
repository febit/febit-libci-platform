/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.service;

import org.febit.lang.protocol.IResponse;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.domain.activity.data.PipelineTriggeredData;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.contract.model.PipelineTriggerParams;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.lifecycle.Lifecycle;
import org.febit.libci.platform.workflow.model.WorkflowErrors;
import org.febit.libci.platform.workflow.repository.PipelinePlanRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.support.LifecycleMetrics;

import lombok.extern.slf4j.Slf4j;

import static org.febit.libci.engine.predefined.Predefined.CI_CONFIG_PATH;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class PipelineTrigger {

    private static final String STATE_CONFLICT_MESSAGE = "Pipeline state conflict: current status is {0}";

    private final Activities activities;

    private final PipelineInitializer initializer;

    private final PipelineRepo repo;
    private final PipelinePlanRepo planRepo;

    private final Lifecycle<PipelineState, StageState, JobState> lifecycle;
    private final LifecycleMetrics metrics;

    private final PipelineVarsService varsService;
    private final PipelineComposer pipelineComposer;

    public IResponse<PipelineStub> trigger(PipelineTriggerParams form) {
        log.info(
                "[Workflow] Pipeline trigger request received repo={} ref={} entry={}",
                form.gitRepoId(), form.ref(), form.entry()
        );

        var inputs = varsService.assemble(form);
        var plan = pipelineComposer.compose(inputs);

        if (plan.stages().isEmpty()) {
            return WorkflowErrors.WORKFLOW_PLAN_EMPTY.response(
                    "Pipeline plan is empty (no {0}), check the CI config at: {1}", "stage", CI_CONFIG_PATH.require(inputs)
            );
        }
        if (plan.jobs().isEmpty()) {
            return WorkflowErrors.WORKFLOW_PLAN_EMPTY.response(
                    "Pipeline plan is empty (no {0}), check the CI config at: {1}", "job", CI_CONFIG_PATH.require(inputs)
            );
        }

        var saved = initializer.savePlan(plan, inputs);
        if (Boolean.TRUE.equals(form.traceIdExclusive()) && !saved.created()) {
            log.info(
                    "[Workflow] Pipeline trigger skipped: duplicate event plan={} traceId={} repo={} kind={}",
                    saved.plan().getId(), form.traceId(), form.gitRepoId(), form.kind()
            );
            return IResponse.ok(null);
        }
        var po = initializer.init(saved.plan().getId());
        var started = start(saved.plan(), po);

        if (started.isFailed()) {
            log.warn(
                    "[Workflow] Pipeline trigger failed pipeline={} traceId={} repo={} kind={} response={}",
                    started.getData(), form.traceId(), form.gitRepoId(), form.kind(), started
            );
            return started;
        }

        log.info(
                "[Workflow] Pipeline triggered pipeline={} traceId={} repo={} kind={}",
                started.getData(), form.traceId(), form.gitRepoId(), form.kind()
        );
        return started;
    }

    public IResponse<PipelineStub> rerun(PipelineStub refer) {
        log.info("[Workflow] Pipeline rerun refer={}", refer);
        var prev = repo.require(refer);
        if (!prev.getStatus().isTerminal()) {
            return LifecycleErrors.LIFECYCLE_PIPELINE_STATE_CONFLICT.response(
                    STATE_CONFLICT_MESSAGE, prev.getStatus()
            );
        }
        var planId = prev.getPlanId();

        var plan = planRepo.require(planId);
        var po = initializer.init(planId);

        var started = start(plan, po);
        if (started.isFailed()) {
            log.warn("[Workflow] Pipeline rerun failed refer={} response={}", refer, started);
        } else {
            log.info("[Workflow] Pipeline rerun succeeded refer={} next={}", refer, started.getData());
        }
        return started;
    }

    private IResponse<PipelineStub> start(PipelinePlanPO plan, PipelinePO po) {
        var projectId = plan.getProjectId();
        var stub = PipelineStub.of(po);
        log.info(
                "[Workflow] Pipeline trigger requested pipelineIid={} projectId={} source={}",
                po.getIid(), projectId, plan.getSource()
        );

        var initResult = lifecycle.pipeline().init(stub).toResponse();
        if (initResult.isFailed()) {
            log.warn(
                    "[Workflow] Pipeline trigger failed pipelineIid={} projectId={} code={}",
                    po.getIid(), projectId, initResult.getCode()
            );
            metrics.pipelines().initFailed();
            return initResult.cleanData();
        }
        var startResult = lifecycle.pipeline().start(stub).toResponse();
        if (startResult.isFailed()) {
            log.warn(
                    "[Workflow] Pipeline trigger failed pipelineIid={} projectId={} code={}",
                    po.getIid(), projectId, startResult.getCode()
            );
            return startResult.cleanData();
        }

        activities.publishAfterCommit(
                PipelineTriggeredData.builder()
                        .pipelineIid(po.getIid())
                        .pipelineName(plan.getName())
                        .branch(plan.getRef())
                        .trigger(plan.getSource().name())
                        .toEvent(projectId, ObjectRef.of(po))
        );
        return IResponse.ok(stub);
    }
}
