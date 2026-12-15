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

import org.febit.libci.engine.model.spec.PipelineSpec;
import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.GitRepoAccess;
import org.febit.libci.platform.common.domain.access.PipelinePlanAccess;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.JobPlanAssembler;
import org.febit.libci.platform.console.assembler.PipelinePlanAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.job.JobPlanVO;
import org.febit.libci.platform.console.model.pipeline.PipelineTriggerForm;
import org.febit.libci.platform.console.model.plan.PipelinePlanBriefVO;
import org.febit.libci.platform.console.model.plan.PipelinePlanFilter;
import org.febit.libci.platform.console.model.plan.PipelinePlanVO;
import org.febit.libci.platform.console.repository.JobPlanRepo;
import org.febit.libci.platform.console.repository.PipelinePlanRepo;
import org.febit.libci.platform.console.service.PipelineTriggerBiz;
import org.febit.libci.platform.workflow.contract.model.PipelinePlanRawVO;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;
import java.util.Map;

@Tag(name = "Pipeline Plans")
@JsonApiMapping({
        "/api/v1/pipeline-plans"
})
@lombok.RequiredArgsConstructor
public class PipelinePlanApi implements IBasicApi {

    private final AppAuth auth;
    private final ProjectAuthing authing;

    private final JobPlanRepo jobPlanRepo;
    private final JobPlanAssembler jobPlanAssembler;
    private final PipelinePlanRepo repo;
    private final PipelinePlanAssembler assembler;

    private final PipelineTriggerBiz triggerService;

    @Operation(description = "Returns pipeline plan by id.")
    @GetMapping("/{id}")
    @Permissions.BasicUser
    public IResponse<PipelinePlanVO> getById(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.pipelinePlans().ensure(PipelinePlanAccess.VIEW, id);
        return ok(assembler.vo(
            repo.require(id)
        ));
    }

    @Operation(description = "Lists pipeline plan job plans.")
    @GetMapping("/{id}/jobs")
    @Permissions.BasicUser
    public IResponse<List<JobPlanVO>> listJobPlans(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.pipelinePlans().ensure(PipelinePlanAccess.VIEW, id);
        return ok(jobPlanAssembler.vo(
            jobPlanRepo.listByPipelinePlanId(id)
        ));
    }

    @Operation(description = "Searches pipeline plan.")
    @PostMapping("/search")
    @Permissions.BasicUser
    public IResponse<Page<PipelinePlanBriefVO>> search(
            Pagination page,
            @RequestBody @Valid PipelinePlanFilter form
    ) {
        form.setAccessBy(auth.sid());
        return ok(assembler.briefVO(
            repo.search(page, form)
        ));
    }

    @Operation(description = "Explains pipeline plan as document.")
    @PostMapping("/explain/document")
    @Permissions.BasicUser
    public IResponse<Map<String, Object>> explainAsDocument(
            @RequestBody @Valid PipelineTriggerForm form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.VIEW, form.getGitRepoId());
        return triggerService.explainAsDocument(form);
    }

    @Operation(description = "Explains pipeline plan as spec.")
    @PostMapping("/explain/spec")
    @Permissions.BasicUser
    public IResponse<PipelineSpec> explainAsSpec(
            @RequestBody @Valid PipelineTriggerForm form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.VIEW, form.getGitRepoId());
        return triggerService.explainAsSpec(form);
    }

    @Operation(description = "Explains pipeline plan as plan.")
    @PostMapping("/explain/plan")
    @Permissions.BasicUser
    public IResponse<PipelinePlanRawVO> explainAsPlan(
            @RequestBody @Valid PipelineTriggerForm form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.VIEW, form.getGitRepoId());
        return triggerService.explainAsPlan(form);
    }
}
