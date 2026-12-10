/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.GitRepoAccess;
import org.febit.libci.platform.common.domain.access.PipelineAccess;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.JobAssembler;
import org.febit.libci.platform.console.assembler.PipelineAssembler;
import org.febit.libci.platform.console.assembler.PipelinePlanAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.job.JobFilter;
import org.febit.libci.platform.console.model.job.JobVO;
import org.febit.libci.platform.console.model.pipeline.PipelineFilter;
import org.febit.libci.platform.console.model.pipeline.PipelineTriggerForm;
import org.febit.libci.platform.console.model.pipeline.PipelineVO;
import org.febit.libci.platform.console.model.plan.PipelinePlanVO;
import org.febit.libci.platform.console.repository.JobRepo;
import org.febit.libci.platform.console.repository.PipelinePlanRepo;
import org.febit.libci.platform.console.repository.PipelineRepo;
import org.febit.libci.platform.console.service.PipelineCommandService;
import org.febit.libci.platform.console.service.PipelineTriggerBiz;
import org.febit.libci.platform.console.service.StateService;
import org.febit.libci.platform.workflow.contract.model.PipelineFullStateVO;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "Pipelines")
@JsonApiMapping("/api/v1/pipelines")
@lombok.RequiredArgsConstructor
public class PipelineApi implements IBasicApi {

    private final AppAuth auth;

    private final ProjectAuthing authing;

    private final PipelineRepo repo;
    private final PipelineAssembler assembler;
    private final PipelinePlanRepo planRepo;
    private final PipelinePlanAssembler planAssembler;
    private final JobRepo jobRepo;
    private final JobAssembler jobAssembler;
    private final StateService stateService;

    private final PipelineTriggerBiz triggerService;

    private final PipelineCommandService commands;

    @Permissions.BasicUser
    @Operation(description = "Searches pipeline.")
    @PostMapping("/search")
    public IResponse<Page<PipelineVO>> search(
            Pagination page,
            @RequestBody @Valid PipelineFilter form
    ) {
        form.setAccessBy(auth.sid());
        return ok(assembler.vo(
            repo.search(page, form)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Triggers pipeline.")
    @PostMapping("/trigger")
    public IResponse<PipelineVO> trigger(
            @RequestBody @Valid PipelineTriggerForm form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.TRIGGER_PIPELINE, form.getGitRepoId());
        var triggered = triggerService.trigger(form);
        var stub = triggered.getData();
        if (stub == null) {
            return triggered.cleanData();
        }
        return ok(assembler.vo(
            repo.require(stub.pipelineId())
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Returns pipeline by id.")
    @GetMapping("/{id}")
    public IResponse<PipelineVO> getById(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.pipeline().ensure(PipelineAccess.VIEW, id);
        return ok(assembler.vo(
            repo.require(id)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Returns pipeline state.")
    @GetMapping("/{id}/state")
    public IResponse<PipelineFullStateVO> state(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.pipeline().ensure(PipelineAccess.VIEW, id);
        return IResponse.ok(stateService.pipeline(id));
    }

    @Permissions.BasicUser
    @Operation(description = "Returns pipeline jobs.")
    @GetMapping("/{id}/jobs")
    @ApiResponse(responseCode = "403", description = "Access denied")
    public IResponse<List<JobVO>> jobs(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.pipeline().ensure(PipelineAccess.VIEW, id);
        var filter = new JobFilter();
        filter.setPipelineId(id);
        return ok(jobAssembler.vo(
            jobRepo.list(filter)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Returns pipeline plan.")
    @GetMapping("/{id}/plan")
    public IResponse<PipelinePlanVO> getPlanByPipelineId(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.pipeline().ensure(PipelineAccess.VIEW, id);
        return ok(planAssembler.vo(
            planRepo.requireByPipelineId(id)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Cancels pipeline.")
    @PostMapping("/{id}/cancel")
    public IResponse<Void> cancel(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.pipeline().ensure(PipelineAccess.MANAGE, id);
        return commands.cancel(id);
    }

    @Permissions.BasicUser
    @Operation(description = "Cancels pipeline orphan.")
    @PostMapping("/{id}/cancel-orphan")
    public IResponse<Void> cancelOrphan(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.pipeline().ensure(PipelineAccess.MANAGE, id);
        return commands.cancelOrphan(id);
    }

    @Permissions.BasicUser
    @Operation(description = "Reruns pipeline.")
    @PostMapping("/{id}/rerun")
    public IResponse<PipelineStub> rerun(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.pipeline().ensure(PipelineAccess.MANAGE, id);
        return commands.rerun(id);
    }

    @Permissions.BasicUser
    @Operation(description = "Returns pipeline recent.")
    @PostMapping("/recent")
    public IResponse<List<PipelineVO>> recent(
            @RequestBody @Valid PipelineFilter form
    ) {
        form.setAccessBy(auth.sid());
        var page = new Pagination();
        page.setPage(1);
        page.setSize(10);
        return ok(assembler.vo(
            repo.search(page, form)).getRows(
        ));
    }
}
