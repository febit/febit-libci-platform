/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.model.account.MfaCodeForm;
import org.febit.libci.platform.console.model.account.MfaEnrollVO;
import org.febit.libci.platform.console.service.AccountMfaService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "User API")
@JsonApiMapping({
        "/api/v1/user/mfa"
})
@lombok.RequiredArgsConstructor
public class UserMfaApi implements IBasicApi {

    private final AccountMfaService service;

    @Permissions.BasicUser
    @Operation(description = "Starts MFA enrollment and returns enrollment material.")
    @PostMapping(value = "/enroll")
    public IResponse<MfaEnrollVO> enroll() {
        return ok(
                service.enroll()
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Enables user mfa.")
    @PostMapping(value = "/enable")
    public IResponse<Void> enable(
            @RequestBody @Valid MfaCodeForm form
    ) {
        service.enable(form);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Disables user mfa.")
    @PostMapping(value = "/disable")
    public IResponse<Void> disable(
            @RequestBody @Valid MfaCodeForm form
    ) {
        service.disable(form);
        return ok();
    }
}
