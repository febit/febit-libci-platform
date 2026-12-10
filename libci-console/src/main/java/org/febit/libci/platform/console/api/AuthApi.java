/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.boot.permission.AnonymousApi;
import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.model.auth.AuthTokenVO;
import org.febit.libci.platform.console.model.auth.LoginForm;
import org.febit.libci.platform.console.model.auth.LoginVO;
import org.febit.libci.platform.console.model.auth.MfaLoginForm;
import org.febit.libci.platform.console.model.auth.PasswordChangeForm;
import org.febit.libci.platform.console.service.AccountService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Auth API")
@JsonApiMapping({
        "/api/v1/auth"
})
@lombok.RequiredArgsConstructor
public class AuthApi implements IBasicApi {

    private final AccountService service;

    @AnonymousApi
    @Operation(description = "Authenticates and issues an access token.")
    @PostMapping(value = "/login")
    public IResponse<LoginVO> login(
            @RequestBody @Valid LoginForm form
    ) {
        return ok(
                service.login(form)
        );
    }

    @AnonymousApi
    @Operation(description = "Returns auth login mfa.")
    @PostMapping(value = "/login/mfa")
    public IResponse<LoginVO> loginMfa(
            @RequestBody @Valid MfaLoginForm form
    ) {
        return ok(
                service.loginMfa(form)
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Rotates the current access token; the previous token is invalidated.")
    @PostMapping(value = "/renew")
    public IResponse<AuthTokenVO> renewToken() {
        return ok(
                service.renewToken()
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Changes auth password.")
    @PostMapping(value = "/change-password")
    public IResponse<Void> changePassword(
            @RequestBody @Valid PasswordChangeForm form
    ) {
        service.changePassword(form);
        return ok();
    }

}
