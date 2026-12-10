/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.GitInstanceAssembler;
import org.febit.libci.platform.console.model.git.GitInstanceFilter;
import org.febit.libci.platform.console.model.git.GitInstanceVO;
import org.febit.libci.platform.console.model.lite.GitInstanceLiteVO;
import org.febit.libci.platform.console.repository.GitInstanceRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "Git Instances")
@Validated
@lombok.RequiredArgsConstructor
@JsonApiMapping("/api/v1/git-instances")
public class GitInstanceApi implements IBasicApi {

    private final GitInstanceRepo repo;
    private final GitInstanceAssembler assembler;

    @Permissions.BasicUser
    @Operation(description = "Lists git instances.")
    @PostMapping("/list")
    public IResponse<List<GitInstanceLiteVO>> list(
            @RequestBody @Valid GitInstanceFilter filter
    ) {
        return ok(
                assembler.liteVO(repo.list(filter))
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Returns public git instance details for clone URL derivation.")
    @GetMapping("/{id}")
    public IResponse<GitInstanceVO> getById(
            @EcmaSafeId @PathVariable Long id
    ) {
        return ok(assembler.vo(repo.require(id)));
    }
}
