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
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.RunnerAssembler;
import org.febit.libci.platform.console.model.lite.RunnerLiteVO;
import org.febit.libci.platform.console.model.runner.RunnerFilter;
import org.febit.libci.platform.console.model.runner.RunnerStateVO;
import org.febit.libci.platform.console.model.runner.RunnerVO;
import org.febit.libci.platform.console.repository.RunnerRepo;
import org.febit.libci.platform.console.service.StateService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "System Runners")
@JsonApiMapping({
        "/api/v1/system/runners"
})
@lombok.RequiredArgsConstructor
public class SystemRunnerApi implements IBasicApi {

    private final RunnerRepo repo;
    private final RunnerAssembler assembler;
    private final StateService stateService;

    @Operation(description = "Returns system runner by id.")
    @GetMapping("/{id}")
    @Permissions.BasicUser
    public IResponse<RunnerVO> getById(
            @EcmaSafeId @PathVariable Long id
    ) {
        return ok(assembler.vo(
                repo.systemView().require(id)
        ));
    }

    @Operation(description = "Returns system runner state.")
    @GetMapping("/{id}/state")
    @Permissions.BasicUser
    public IResponse<RunnerStateVO> state(
            @EcmaSafeId @PathVariable Long id
    ) {
        repo.systemView().check(id);
        return ok(
                stateService.runner(id)
        );
    }

    @Operation(description = "Lists system runner.")
    @PostMapping("/list")
    @Permissions.BasicUser
    public IResponse<List<RunnerLiteVO>> list(
            @RequestBody @Valid RunnerFilter form
    ) {
        form.setScope(RunnerScope.SYSTEM);
        form.setProjectId(null);
        form.setGitRepoId(null);
        return ok(assembler.liteVO(
            repo.list(form)
        ));
    }

    @Operation(description = "Searches system runner.")
    @PostMapping("/search")
    @Permissions.BasicUser
    public IResponse<Page<RunnerVO>> search(
            Pagination page,
            @RequestBody @Valid RunnerFilter form
    ) {
        form.setScope(RunnerScope.SYSTEM);
        form.setProjectId(null);
        form.setGitRepoId(null);
        return ok(assembler.vo(repo.search(page, form)));
    }
}
