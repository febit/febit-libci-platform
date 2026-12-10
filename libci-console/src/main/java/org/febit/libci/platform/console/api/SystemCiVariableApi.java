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
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.ci.CiVariableScope;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.CiVariableAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.ci.CiVariableFilter;
import org.febit.libci.platform.console.model.ci.CiVariableVO;
import org.febit.libci.platform.console.repository.CiVariableRepo;
import org.febit.libci.platform.console.service.CiVariableUnmaskService;
import org.febit.libci.platform.console.util.ConsoleErrors;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;

@Tag(name = "System CI Variables")
@JsonApiMapping({
        "/api/v1/system/ci-variables"
})
@Validated
@lombok.RequiredArgsConstructor
public class SystemCiVariableApi implements IBasicApi {

    private final CiVariableRepo common;
    private final CiVariableAssembler assembler;
    private final CiVariableUnmaskService unmask;
    private final ProjectAuthing authing;

    @Permissions.BasicUser
    @Operation(description = "Returns system ci variable by key.")
    @GetMapping("/{key}/{namespace}")
    public IResponse<CiVariableVO> getByKey(
            @Size(max = FieldLimits.MAX_CI_VARIABLE_KEY_LENGTH) @PathVariable String key,
            @Size(max = FieldLimits.MAX_NAMESPACE_LENGTH) @PathVariable String namespace,
            @Parameter(
                    description = "Ask for the plaintext; a hidden variable stays sealed and the call is denied"
            )
            @Nullable @RequestParam(required = false) Boolean unmasked
    ) {
        var po = common.systemView().require(key, namespace);
        var vo = assembler.vo(po);
        unmask.revealMasked(vo, resolveUnmasked(unmasked));
        return ok(vo);
    }

    @Permissions.BasicUser
    @Operation(description = "Lists system ci variable.")
    @PostMapping("/list")
    public IResponse<List<CiVariableVO>> list(@RequestBody @Valid CiVariableFilter form) {
        form.limitScope(CiVariableScope.SYSTEM, null, null);
        var vos = assembler.vo(common.list(form));
        return ok(resolveUnmasked(form.getUnmasked()) ? unmask.revealMaskedAll(vos) : vos);
    }

    @Permissions.BasicUser
    @Operation(description = "Searches system ci variable.")
    @PostMapping("/search")
    public IResponse<Page<CiVariableVO>> search(
            Pagination page,
            @RequestBody @Valid CiVariableFilter form
    ) {
        form.limitScope(CiVariableScope.SYSTEM, null, null);
        var result = assembler.vo(common.search(page, form));
        return ok(resolveUnmasked(form.getUnmasked()) ? unmask.revealMaskedAll(result) : result);
    }

    private boolean resolveUnmasked(@Nullable Boolean requested) {
        if (!Boolean.TRUE.equals(requested)) {
            return false;
        }
        ConsoleErrors.CONSOLE_ACCESS_DENIED.whenFalse(
                authing.isAdmin(), "Viewing masked system ci-variable requires admin"
        );
        return true;
    }
}
