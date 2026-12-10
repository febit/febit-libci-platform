/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.console.avatar.AvatarHttp;
import org.febit.libci.platform.console.avatar.AvatarOwner;
import org.febit.libci.platform.console.avatar.AvatarService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Account Avatars")
@Validated
@Controller
@ResponseBody
@RequestMapping("/api/v1/accounts")
@lombok.RequiredArgsConstructor
public class AccountAvatarApi implements IBasicApi {

    private final AvatarService avatars;

    @Permissions.BasicUser
    @Operation(description = "Returns account avatar.")
    @GetMapping("/{id}/avatar")
    @ApiResponse(responseCode = "200", description = "Binary avatar image")
    @ApiResponse(responseCode = "404", description = "Avatar not found, or caller has no access")
    public ResponseEntity<byte[]> avatar(
            @EcmaSafeId @PathVariable Long id,
            @RequestParam(defaultValue = "0") int rev,
            @RequestParam(defaultValue = "64") int size
    ) {
        return AvatarHttp.derived(avatars, AvatarOwner.ACCOUNT, id, rev, size);
    }
}
