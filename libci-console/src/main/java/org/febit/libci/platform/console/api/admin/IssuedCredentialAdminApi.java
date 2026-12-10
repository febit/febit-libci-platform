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
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.IssuedCredentialAssembler;
import org.febit.libci.platform.console.model.iam.IssuedCredentialAdminVO;
import org.febit.libci.platform.console.model.iam.IssuedCredentialFilter;
import org.febit.libci.platform.console.model.iam.IssuedCredentialTokenForm;
import org.febit.libci.platform.console.repository.IssuedCredentialRepo;
import org.febit.libci.platform.console.service.admin.IssuedCredentialAdminService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

@Tag(name = "Admin / Issued Credentials")
@JsonApiMapping({
        "/api/v1/admin/issued-credentials"
})
@lombok.RequiredArgsConstructor
public class IssuedCredentialAdminApi implements IBasicApi {

    private final IssuedCredentialRepo repo;
    private final IssuedCredentialAssembler assembler;
    private final IssuedCredentialAdminService service;
    private final IssuedCredentialRegistry registry;

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Searches issued credentials.")
    @PostMapping("/search")
    public IResponse<Page<IssuedCredentialAdminVO>> search(
            Pagination page,
            @RequestBody @Valid IssuedCredentialFilter form
    ) {
        return ok(service.search(page, form));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Returns issued credentials by scope.")
    @GetMapping("/by-scope")
    public IResponse<List<IssuedCredentialAdminVO>> byScope(
            @RequestParam IssuedCredentialScope scopeType,
            @RequestParam String scopeId
    ) {
        return ok(assembler.adminVO(
            repo.listByScope(scopeType, scopeId)
        ));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Returns expiring issued credentials.")
    @GetMapping("/expiring")
    public IResponse<List<IssuedCredentialAdminVO>> expiring(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant before
    ) {
        return ok(assembler.adminVO(
            repo.listExpiringWithin(Instant.now(), before)
        ));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Revokes an issued credential.")
    @PostMapping("/{id}/revoke")
    public IResponse<Void> revoke(
            @EcmaSafeId @PathVariable("id") Long id
    ) {
        registry.revoke(id);
        return ok();
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Returns an issued credential by token, or empty data when unregistered.")
    @PostMapping("/by-token")
    public IResponse<@Nullable IssuedCredentialAdminVO> findByToken(
            @RequestBody @Valid IssuedCredentialTokenForm form
    ) {
        return ok(service.findByToken(form));
    }

}
