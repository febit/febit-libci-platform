/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.CiVariableAssembler;
import org.febit.libci.platform.console.model.ci.CiVariableUpsertForm;
import org.febit.libci.platform.console.model.ci.CiVariableVO;
import org.febit.libci.platform.console.repository.CiVariableRepo;
import org.febit.libci.platform.console.service.CiVariableUnmaskService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

@Tag(name = "Admin / System CI Variables")
@JsonApiMapping({
        "/api/v1/admin/system/ci-variables"
})
@Validated
@lombok.RequiredArgsConstructor
public class SystemCiVariableAdminApi implements IBasicApi {

    private final CiVariableRepo repo;
    private final CiVariableAssembler assembler;
    private final CiVariableUnmaskService unmask;

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Creates or updates a system CI variable.")
    @PostMapping("")
    public IResponse<CiVariableVO> upsert(@RequestBody @Valid CiVariableUpsertForm form) {
        repo.upsertSystem(form);
        var vo = assembler.vo(
                repo.systemView().require(form.getKey(), form.getNamespace())
        );
        unmask.revealMasked(vo);
        return ok(vo);
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Updates a system CI variable.")
    @PutMapping("/{key}/{namespace}")
    public IResponse<CiVariableVO> update(
            @Size(max = FieldLimits.MAX_CI_VARIABLE_KEY_LENGTH) @PathVariable String key,
            @Size(max = FieldLimits.MAX_NAMESPACE_LENGTH) @PathVariable String namespace,
            @RequestBody @Valid CiVariableUpsertForm form
    ) {
        repo.updateSystem(key, namespace, form);
        var vo = assembler.vo(
                repo.systemView().require(key, namespace)
        );
        unmask.revealMasked(vo);
        return ok(vo);
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Deletes a system CI variable.")
    @DeleteMapping("/{key}/{namespace}")
    public IResponse<Void> delete(
            @Size(max = FieldLimits.MAX_CI_VARIABLE_KEY_LENGTH) @PathVariable String key,
            @Size(max = FieldLimits.MAX_NAMESPACE_LENGTH) @PathVariable String namespace
    ) {
        repo.deleteSystem(key, namespace);
        return ok();
    }
}
