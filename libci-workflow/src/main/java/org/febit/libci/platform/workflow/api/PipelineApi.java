/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.api;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import org.febit.libci.engine.model.spec.PipelineSpec;
import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.workflow.contract.model.JobStateVO;
import org.febit.libci.platform.workflow.contract.model.PipelinePlanRawVO;
import org.febit.libci.platform.workflow.contract.model.PipelineStateVO;
import org.febit.libci.platform.workflow.contract.model.PipelineTriggerParams;
import org.febit.libci.platform.workflow.contract.model.StageStateVO;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.lifecycle.Lifecycle;
import org.febit.libci.platform.workflow.service.OrphanTerminationService;
import org.febit.libci.platform.workflow.service.PipelineExplainBiz;
import org.febit.libci.platform.workflow.service.PipelineTrigger;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.PipelineStore;
import org.febit.libci.platform.workflow.store.StageStore;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@Tag(name = "Workflow Pipelines")
@JsonApiMapping("/api/v1/workflow/pipelines")
@lombok.RequiredArgsConstructor
public class PipelineApi implements IBasicApi {

    private final PipelineTrigger trigger;
    private final Lifecycle<PipelineState, StageState, JobState> lifecycle;
    private final OrphanTerminationService orphanTermination;
    private final PipelineExplainBiz explainBiz;

    private final PipelineStore pipelineStore;
    private final StageStore stageStore;
    private final JobStore jobStore;

    @Permissions.Internal
    @Operation(description = "Returns pipeline state.")
    @GetMapping("/{id}/state")
    public IResponse<PipelineStateVO> state(
            @PathVariable Long id
    ) {
        var stateRecord = pipelineStore.find(PipelineStub.of(id));
        var state = stateRecord == null
                ? null
                : PipelineStateVO.of(stateRecord.key(), stateRecord.value(), stateRecord.version());
        Errors.NOT_FOUND.whenNull(state, "Pipeline state not found: {0}", id);
        assert state != null;
        return ok(state);
    }

    @Permissions.Internal
    @Operation(description = "Returns pipeline stages.")
    @GetMapping("/{id}/stages")
    public IResponse<List<StageStateVO>> stages(
            @PathVariable Long id
    ) {
        return ok(stageStore.listIn(PipelineStub.of(id)).stream()
                .map(r -> StageStateVO.of(r.key(), r.value(), r.version()))
                .toList());
    }

    @Permissions.Internal
    @Operation(description = "Returns pipeline stage state.")
    @GetMapping("/{id}/stages/{stageIid}/state")
    public IResponse<StageStateVO> stageState(
            @PathVariable Long id,
            @PathVariable Integer stageIid
    ) {
        var stage = StageStub.of(PipelineStub.of(id), stageIid);
        var r = stageStore.find(stage);
        var state = r == null
                ? null
                : StageStateVO.of(r.key(), r.value(), r.version());
        Errors.NOT_FOUND.whenNull(state, "Stage state not found: {0}", stage);
        assert state != null;
        return ok(state);
    }

    @Permissions.Internal
    @Operation(description = "Returns pipeline stage jobs.")
    @GetMapping("/{id}/stages/{stageIid}/jobs")
    public IResponse<List<JobStateVO>> stageJobs(
            @PathVariable Long id,
            @PathVariable Integer stageIid
    ) {
        return ok(jobStore.listIn(StageStub.of(PipelineStub.of(id), stageIid)).stream()
                .map(r -> JobStateVO.of(r.key(), r.value(), r.version()))
                .toList());
    }

    @Permissions.Internal
    @Operation(description = "Returns pipeline jobs.")
    @GetMapping("/{id}/jobs")
    public IResponse<List<JobStateVO>> jobs(
            @PathVariable Long id
    ) {
        return ok(jobStore.listIn(PipelineStub.of(id)).stream()
                .map(r -> JobStateVO.of(r.key(), r.value(), r.version()))
                .toList());
    }

    @Permissions.Internal
    @Operation(description = "Explains pipeline as document.")
    @PostMapping("/explain/document")
    @ApiResponse(responseCode = "400", description = "Missing required plan input variable")
    @ApiResponse(responseCode = "422", description = "Plan is empty, or the CI configuration / ref is invalid")
    public IResponse<Map<String, Object>> explainAsDocument(
            @RequestBody @Valid PipelineTriggerParams form
    ) {
        return ok(explainBiz.explainAsDocument(form));
    }

    @Permissions.Internal
    @Operation(description = "Explains pipeline as spec.")
    @PostMapping("/explain/spec")
    @ApiResponse(responseCode = "400", description = "Missing required plan input variable")
    @ApiResponse(responseCode = "422", description = "Plan is empty, or the CI configuration / ref is invalid")
    public IResponse<PipelineSpec> explainAsSpec(
            @RequestBody @Valid PipelineTriggerParams form
    ) {
        return ok(explainBiz.explainAsSpec(form));
    }

    @Permissions.Internal
    @Operation(description = "Explains pipeline as plan.")
    @PostMapping("/explain/plan")
    @ApiResponse(responseCode = "400", description = "Missing required plan input variable")
    @ApiResponse(responseCode = "422", description = "Plan is empty, or the CI configuration / ref is invalid")
    public IResponse<PipelinePlanRawVO> explainAsPlan(
            @RequestBody @Valid PipelineTriggerParams form
    ) {
        return ok(explainBiz.explainAsPlan(form));
    }

    @Permissions.Internal
    @Operation(description = "Triggers pipeline.")
    @PostMapping("/trigger")
    @ApiResponse(responseCode = "400", description = "Missing required plan input variable")
    @ApiResponse(responseCode = "409", description = "Plan conflict for this event id; retry with the same event id")
    @ApiResponse(responseCode = "422", description = "Plan is empty, or the CI configuration / ref is invalid")
    public IResponse<PipelineStub> trigger(
            @RequestBody @Valid PipelineTriggerParams form
    ) {
        return trigger.trigger(form);
    }

    @Permissions.Internal
    @Operation(description = "Reruns pipeline.")
    @PostMapping("/{id}/rerun")
    public IResponse<PipelineStub> rerun(
            @PathVariable Long id
    ) {
        return trigger.rerun(PipelineStub.of(id));
    }

    @Permissions.Internal
    @Operation(description = "Cancels pipeline.")
    @PostMapping("/{id}/cancel")
    public IResponse<Void> cancel(
            @PathVariable Long id
    ) {
        var stub = PipelineStub.of(id);
        log.debug("[Workflow] Pipeline cancel received pipeline={}", stub);
        var result = lifecycle.pipeline().cancel(stub);
        if (!result.isOk()) {
            log.warn("[Workflow] Failed to cancel pipeline: pipeline={} result={}", stub, result);
        }
        return result.toResponse();
    }

    @Permissions.Internal
    @Operation(description = "Cancels pipeline orphan.")
    @PostMapping("/{id}/cancel-orphan")
    public IResponse<Void> cancelOrphan(
            @PathVariable Long id
    ) {
        var stub = PipelineStub.of(id);
        log.debug("[Workflow] Orphan cancel received pipeline={}", stub);
        var result = orphanTermination.cancel(stub);
        if (result.isFailed()) {
            log.warn("[Workflow] Failed to cancel orphan pipeline: pipeline={} response={}", stub, result);
        }
        return result;
    }

    @Permissions.Internal
    @Operation(description = "Advances pipeline.")
    @PostMapping("/{id}/advance")
    public IResponse<Void> advance(
            @PathVariable Long id
    ) {
        var stub = PipelineStub.of(id);
        log.debug("[Workflow] Pipeline advance received pipeline={}", stub);
        var result = lifecycle.pipeline().advance(stub);
        if (!result.isOk()) {
            log.warn("[Workflow] Failed to advance pipeline: pipeline={} result={}", stub, result);
        }
        return result.toVoidResponse();
    }
}
