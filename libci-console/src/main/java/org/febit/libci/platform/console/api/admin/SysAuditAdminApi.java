/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.SysAuditAssembler;
import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.audit.SysAuditAdminVO;
import org.febit.libci.platform.console.model.audit.SysAuditFilter;
import org.febit.libci.platform.console.repository.SysAuditRepo;
import org.febit.libci.platform.console.util.PageUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.UUID;

@Tag(name = "Admin / Audits")
@JsonApiMapping("/api/v1/admin/audits")
@lombok.RequiredArgsConstructor
public class SysAuditAdminApi implements IBasicApi {

    private final SysAuditRepo repo;
    private final SysAuditAssembler assembler;

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Searches system audit entries.")
    @PostMapping("/search")
    public IResponse<KeysetPage<SysAuditAdminVO, UUID>> search(
            @RequestParam(defaultValue = "50") int size,
            @RequestBody @Valid SysAuditFilter form
    ) {
        return ok(assembler.vo(
            repo.search(PageUtils.clampSize(size), form)
        ));
    }
}
