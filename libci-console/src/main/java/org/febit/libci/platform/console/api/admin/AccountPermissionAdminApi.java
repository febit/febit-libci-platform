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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.PermissionAuthService;
import org.febit.libci.platform.common.auth.PermissionCodes;
import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.AccountPermissionAssembler;
import org.febit.libci.platform.console.model.account.AccountPermissionFilter;
import org.febit.libci.platform.console.model.account.AccountPermissionVO;
import org.febit.libci.platform.console.model.auth.PermissionAuthorizeForm;
import org.febit.libci.platform.console.repository.AccountPermissionRepo;
import org.febit.libci.platform.console.util.ConsoleErrors;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;
import java.util.Set;

@Tag(name = "Admin / Account Permissions")
@JsonApiMapping({
        "/api/v1/admin/account-permissions"
})
@lombok.RequiredArgsConstructor
public class AccountPermissionAdminApi implements IBasicApi {

    private final AccountPermissionRepo repo;
    private final AccountPermissionAssembler assembler;
    private final AppAuth auth;
    private final PermissionAuthService permissionAuthService;

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Lists account permission grants.")
    @PostMapping("/list")
    public IResponse<List<AccountPermissionVO>> list(
            @RequestBody @Valid AccountPermissionFilter form
    ) {
        return ok(assembler.vo(
            repo.list(form)
        ));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Searches account permission grants.")
    @PostMapping("/search")
    public IResponse<Page<AccountPermissionVO>> search(
            Pagination page,
            @RequestBody @Valid AccountPermissionFilter form
    ) {
        return ok(assembler.vo(
            repo.search(page, form)
        ));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Removes account permission grants.")
    @PostMapping("/by-account/{accountId}/remove")
    public IResponse<Void> remove(
            @EcmaSafeId @PathVariable Long accountId,
            @RequestBody @Valid PermissionAuthorizeForm form
    ) {
        repo.remove(accountId, form.getPermissions());
        return ok();
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Adds the listed permissions on top of the current grants. Granting the admin permission requires an admin.")
    @PatchMapping("/by-account/{accountId}")
    public IResponse<Void> add(
            @EcmaSafeId @PathVariable Long accountId,
            @RequestBody @Valid PermissionAuthorizeForm form
    ) {
        ensureAdminCanGrant(form.getPermissions());
        repo.add(accountId, form.getPermissions());
        return ok();
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Replaces the full permission set for the account. Granting the admin permission requires an admin.")
    @PutMapping("/by-account/{accountId}")
    public IResponse<Void> set(
            @EcmaSafeId @PathVariable Long accountId,
            @RequestBody @Valid PermissionAuthorizeForm form
    ) {
        ensureAdminCanGrant(form.getPermissions());
        repo.set(accountId, form.getPermissions());
        return ok();
    }

    private void ensureAdminCanGrant(Set<String> permissions) {
        if (!permissions.contains(PermissionCodes.ADMIN)) {
            return;
        }
        ConsoleErrors.CONSOLE_ACCESS_DENIED.whenFalse(
                permissionAuthService.isAdmin(auth),
                "Only an admin can grant the admin permission"
        );
    }

}
