/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.GitRepoAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.ref.GitRefListVO;
import org.febit.libci.platform.console.model.ref.GitRefQueryForm;
import org.febit.libci.platform.console.service.GitRepoRefService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;

@Tag(name = "Git Repo Refs")
@JsonApiMapping({
        "/api/v1/git-repos"
})
@lombok.RequiredArgsConstructor
public class GitRepoRefApi implements IBasicApi {

    private final ProjectAuthing authing;
    private final GitRepoRefService service;

    @Permissions.BasicUser
    @Operation(description = "Lists git repo refs from the requested source, flattening local and remote reads.")
    @PostMapping("/{repoId}/refs/list")
    public IResponse<GitRefListVO> list(
            @EcmaSafeId @PathVariable Long repoId,
            @Parameter(description = "Rows to return; out-of-range values are clamped")
            @Nullable @RequestParam(required = false) Integer limit,
            @RequestBody @Valid GitRefQueryForm form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.VIEW, repoId);
        return ok(service.list(repoId, form, limit));
    }
}
