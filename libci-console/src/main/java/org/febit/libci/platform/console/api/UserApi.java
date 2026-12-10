/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.AccountAssembler;
import org.febit.libci.platform.console.model.account.AccountUpdateForm;
import org.febit.libci.platform.console.model.account.AccountVO;
import org.febit.libci.platform.console.repository.AccountPermissionRepo;
import org.febit.libci.platform.console.repository.AccountRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.Collection;

@Tag(name = "User API")
@JsonApiMapping({
        "/api/v1/user"
})
@lombok.RequiredArgsConstructor
public class UserApi implements IBasicApi {

    private final AppAuth auth;
    private final AccountRepo accountRepo;
    private final AccountPermissionRepo accountPermissionRepo;
    private final AccountAssembler accountAssembler;

    @Permissions.BasicUser
    @Operation(description = "Returns the current user.")
    @GetMapping
    public IResponse<AccountVO> me(
    ) {
        return ok(
                accountAssembler.vo(accountRepo.me())
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Returns user permissions.")
    @GetMapping(value = "/permissions")
    public IResponse<Collection<String>> permissions() {
        return ok(
                accountPermissionRepo.listMyPermissions()
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Updates user.")
    @PutMapping
    public IResponse<AccountVO> update(
            @RequestBody @Valid AccountUpdateForm form
    ) {
        accountRepo.updateSelf(auth.sid(), form.getDisplayName());
        return ok(accountAssembler.vo(
            accountRepo.me()
        ));
    }

}
