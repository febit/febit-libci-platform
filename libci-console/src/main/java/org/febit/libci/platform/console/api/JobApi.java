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
import org.febit.libci.platform.common.domain.access.JobAccess;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.JobAssembler;
import org.febit.libci.platform.console.assembler.JobPlanAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.job.JobFilter;
import org.febit.libci.platform.console.model.job.JobPlanVO;
import org.febit.libci.platform.console.model.job.JobVO;
import org.febit.libci.platform.console.model.job.JobVarVO;
import org.febit.libci.platform.console.repository.JobPlanRepo;
import org.febit.libci.platform.console.repository.JobRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "Jobs")
@JsonApiMapping({
        "/api/v1/jobs"
})
@lombok.RequiredArgsConstructor
public class JobApi implements IBasicApi {

    private final JobRepo repo;
    private final JobAssembler assembler;
    private final JobPlanRepo jobPlanRepo;
    private final JobPlanAssembler jobPlanAssembler;
    private final ProjectAuthing authing;
    private final AppAuth auth;

    @Permissions.BasicUser
    @Operation(description = "Returns job by id.")
    @GetMapping("/{id}")
    public IResponse<JobVO> getById(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.jobs().ensure(JobAccess.VIEW, id);
        return ok(assembler.vo(
            repo.require(id)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Returns job plan.")
    @GetMapping("/{id}/plan")
    public IResponse<JobPlanVO> getPlan(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.jobs().ensure(JobAccess.VIEW, id);
        return ok(jobPlanAssembler.vo(
            jobPlanRepo.requireByJobId(id)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Lists job vars.")
    @GetMapping("/{id}/vars")
    public IResponse<List<JobVarVO>> listVars(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.jobs().ensure(JobAccess.VIEW, id);
        return ok(jobPlanAssembler.varsVO(
            jobPlanRepo.listVarsByJobId(id)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Lists job.")
    @PostMapping("/list")
    public IResponse<List<JobVO>> list(
            @RequestBody @Valid JobFilter filter
    ) {
        filter.setAccessBy(auth.sid());
        return ok(
                assembler.vo(repo.list(filter))
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Searches job.")
    @PostMapping("/search")
    public IResponse<Page<JobVO>> search(
            Pagination page,
            @RequestBody @Valid JobFilter filter
    ) {
        filter.setAccessBy(auth.sid());
        return ok(
                assembler.vo(repo.search(page, filter))
        );
    }
}
