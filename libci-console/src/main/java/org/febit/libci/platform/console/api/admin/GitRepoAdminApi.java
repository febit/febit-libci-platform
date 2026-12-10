/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.GitRepoAssembler;
import org.febit.libci.platform.console.model.git.GitRepoAdminFilter;
import org.febit.libci.platform.console.model.git.GitRepoAdminVO;
import org.febit.libci.platform.console.repository.GitRepoRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Admin / Git Repos")
@Validated
@lombok.RequiredArgsConstructor
@JsonApiMapping("/api/v1/admin/git-repos")
public class GitRepoAdminApi implements IBasicApi {

    private final GitRepoRepo repo;
    private final GitRepoAssembler assembler;

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Searches git repos across all projects.")
    @PostMapping("/search")
    public IResponse<Page<GitRepoAdminVO>> search(
            Pagination page,
            @RequestBody @Valid GitRepoAdminFilter filter
    ) {
        return ok(assembler.adminVO(repo.search(page, filter)));
    }
}
