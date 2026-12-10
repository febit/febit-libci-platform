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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.GitRepoAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.GitCommitAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.commit.GitCommitQueryForm;
import org.febit.libci.platform.console.model.lite.GitCommitLiteVO;
import org.febit.libci.platform.console.service.GitCommitService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Git Repo Commits")
@JsonApiMapping({
        "/api/v1/git-repos"
})
@lombok.RequiredArgsConstructor
public class GitRepoCommitApi implements IBasicApi {

    private final ProjectAuthing authing;
    private final GitCommitService service;
    private final GitCommitAssembler assembler;

    @Permissions.BasicUser
    @Operation(description = "Searches git repo commits from the requested source.")
    @PostMapping("/{repoId}/commits/search")
    public IResponse<Page<GitCommitLiteVO>> search(
            Pagination page,
            @EcmaSafeId @PathVariable Long repoId,
            @RequestBody @Valid GitCommitQueryForm form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.VIEW, repoId);
        return ok(assembler.liteVO(
            service.search(repoId, form, page)
        ));
    }
}
