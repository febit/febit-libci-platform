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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.AccountAssembler;
import org.febit.libci.platform.console.model.account.AccountAdminFilter;
import org.febit.libci.platform.console.model.account.AccountCreateForm;
import org.febit.libci.platform.console.model.account.AccountUpdateForm;
import org.febit.libci.platform.console.model.account.AccountVO;
import org.febit.libci.platform.console.model.auth.PasswordResetForm;
import org.febit.libci.platform.console.repository.AccountRepo;
import org.febit.libci.platform.console.service.AccountService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "Admin / Accounts")
@JsonApiMapping({
        "/api/v1/admin/accounts"
})
@lombok.RequiredArgsConstructor
public class AccountAdminApi implements IBasicApi {

    private final AccountRepo repo;
    private final AccountAssembler assembler;
    private final AccountService service;

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Returns an account by id.")
    @GetMapping("/{id}")
    public IResponse<AccountVO> getById(
            @EcmaSafeId @PathVariable Long id
    ) {
        return ok(assembler.vo(
            repo.require(id)
        ));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Searches accounts.")
    @PostMapping("/search")
    public IResponse<Page<AccountVO>> search(
            Pagination page,
            @RequestBody @Valid AccountAdminFilter form
    ) {
        return ok(assembler.vo(
            repo.search(page, form)
        ));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Creates an account.")
    @PostMapping("")
    public IResponse<AccountVO> create(
            @RequestBody @Valid AccountCreateForm form
    ) {
        return ok(assembler.vo(
            repo.create(form)
        ));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Resets an account password.")
    @PostMapping("/{id}/password/reset")
    public IResponse<Void> resetPassword(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid PasswordResetForm form
    ) {
        service.resetPassword(id, form.getPassword());
        return ok();
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Resets an account's MFA enrollment.")
    @PostMapping("/{id}/mfa/reset")
    public IResponse<Void> resetMfa(
            @EcmaSafeId @PathVariable Long id
    ) {
        service.resetMfa(id);
        return ok();
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Updates an account.")
    @PutMapping("/{id}")
    public IResponse<AccountVO> update(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid AccountUpdateForm form
    ) {
        repo.update(id, form);
        return ok(assembler.vo(
            repo.require(id)
        ));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Enables an account.")
    @PostMapping("/{id}/enable")
    public IResponse<Void> enable(
            @EcmaSafeId @PathVariable Long id
    ) {
        repo.enable(id);
        return ok();
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Blocks an account (temporary, reversible).")
    @PostMapping("/{id}/block")
    public IResponse<Void> block(
            @EcmaSafeId @PathVariable Long id
    ) {
        repo.block(id);
        return ok();
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Deactivates an account (reversible, keeps data and username).")
    @PostMapping("/{id}/deactivate")
    public IResponse<Void> deactivate(
            @EcmaSafeId @PathVariable Long id
    ) {
        repo.deactivate(id);
        return ok();
    }

    @Permissions.Admin
    @Operation(description = "Deletes an account by id.")
    @DeleteMapping("/{id}")
    public IResponse<Void> deleteById(
            @EcmaSafeId @PathVariable Long id
    ) {
        repo.deleteById(id);
        return ok();
    }

    @Permissions.Admin
    @Operation(description = "Deletes accounts by ids.")
    @DeleteMapping(params = "ids")
    public IResponse<Void> deleteByIds(
            @RequestParam List<@EcmaSafeId Long> ids
    ) {
        repo.deleteByIds(ids);
        return ok();
    }
}
