/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.avatar.AvatarMeta;
import org.febit.libci.platform.console.assembler.AccountAssembler;
import org.febit.libci.platform.console.avatar.AvatarHttp;
import org.febit.libci.platform.console.avatar.AvatarOwner;
import org.febit.libci.platform.console.avatar.AvatarService;
import org.febit.libci.platform.console.avatar.AvatarUploadResult;
import org.febit.libci.platform.console.model.account.AccountVO;
import org.febit.libci.platform.console.model.avatar.AvatarForm;
import org.febit.libci.platform.console.repository.AccountRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "User Avatars")
@Validated
@Controller
@ResponseBody
@RequestMapping("/api/v1/user/avatar")
@lombok.RequiredArgsConstructor
public class UserAvatarApi implements IBasicApi {

    private final AppAuth auth;
    private final AvatarService avatars;
    private final AccountRepo repo;
    private final AccountAssembler accountAssembler;

    @Permissions.BasicUser
    @Operation(description = "Sets the user avatar to the cropped uploaded image.")
    @PutMapping(
            produces = MediaType.APPLICATION_JSON_VALUE,
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public IResponse<AccountVO> set(
            @RequestBody @Valid AvatarForm form
    ) {
        var id = auth.sid();
        avatars.apply(AvatarOwner.ACCOUNT, id, form.getCrop());
        return ok(accountAssembler.vo(repo.require(id)));
    }

    @Permissions.BasicUser
    @Operation(description = "Deletes the user avatar.")
    @DeleteMapping(
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public IResponse<Void> delete() {
        var id = auth.sid();
        avatars.delete(AvatarOwner.ACCOUNT, id);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Uploads user avatar.")
    @PostMapping(
            path = "/uploads",
            produces = MediaType.APPLICATION_JSON_VALUE,
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public IResponse<AvatarUploadResult> upload(
            @RequestPart("file") MultipartFile file
    ) {
        return ok(
                avatars.upload(AvatarOwner.ACCOUNT, auth.sid(), file)
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Returns user avatar original.")
    @GetMapping("/original")
    @ApiResponse(responseCode = "200", description = "Binary original avatar image")
    @ApiResponse(responseCode = "404", description = "Avatar not found, or caller has no access")
    public ResponseEntity<byte[]> original() {
        return AvatarHttp.original(avatars, AvatarOwner.ACCOUNT, auth.sid());
    }

    @Permissions.BasicUser
    @Operation(description = "Returns user avatar meta.")
    @GetMapping(
            path = "/meta",
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public IResponse<AvatarMeta> meta() {
        return ok(
                avatars.meta(AvatarOwner.ACCOUNT, auth.sid())
        );
    }
}
