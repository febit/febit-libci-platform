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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.SpaceAccess;
import org.febit.libci.platform.common.domain.avatar.AvatarMeta;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.console.assembler.ProjectSpaceAssembler;
import org.febit.libci.platform.console.auth.ProjectSpaceAuthing;
import org.febit.libci.platform.console.avatar.AvatarHttp;
import org.febit.libci.platform.console.avatar.AvatarOwner;
import org.febit.libci.platform.console.avatar.AvatarService;
import org.febit.libci.platform.console.avatar.AvatarUploadResult;
import org.febit.libci.platform.console.model.avatar.AvatarForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceVO;
import org.febit.libci.platform.console.repository.ProjectSpaceRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Project Space Avatars")
@Validated
@Controller
@ResponseBody
@RequestMapping("/api/v1/project-spaces/{id}/avatar")
@lombok.RequiredArgsConstructor
public class ProjectSpaceAvatarApi implements IBasicApi {

    private final AvatarService avatars;
    private final ProjectSpaceRepo repo;
    private final ProjectSpaceAssembler spaceAssembler;
    private final ProjectSpaceAuthing authing;

    @Permissions.BasicUser
    @Operation(description = "Sets the project space avatar to the cropped uploaded image.")
    @PutMapping(
            produces = MediaType.APPLICATION_JSON_VALUE,
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public IResponse<ProjectSpaceVO> set(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid AvatarForm form
    ) {
        authing.space().ensure(SpaceAccess.MANAGE_SETTINGS, id);
        avatars.apply(AvatarOwner.PROJECT_SPACE, id, form.getCrop());
        return ok(spaceAssembler.vo(repo.require(id)));
    }

    @Permissions.BasicUser
    @Operation(description = "Deletes the project space avatar.")
    @DeleteMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public IResponse<Void> delete(@EcmaSafeId @PathVariable Long id) {
        authing.space().ensure(SpaceAccess.MANAGE_SETTINGS, id);
        avatars.delete(AvatarOwner.PROJECT_SPACE, id);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Uploads project space avatar.")
    @PostMapping(
            path = "/uploads",
            produces = MediaType.APPLICATION_JSON_VALUE,
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public IResponse<AvatarUploadResult> upload(
            @EcmaSafeId @PathVariable Long id,
            @RequestPart("file") MultipartFile file
    ) {
        authing.space().ensure(SpaceAccess.MANAGE_SETTINGS, id);
        return ok(
                avatars.upload(AvatarOwner.PROJECT_SPACE, id, file)
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Returns project space avatar.")
    @GetMapping
    @ApiResponse(responseCode = "200", description = "Binary avatar image")
    @ApiResponse(responseCode = "404", description = "Avatar not found, or caller has no access")
    public ResponseEntity<byte[]> get(
            @EcmaSafeId @PathVariable Long id,
            @RequestParam(defaultValue = "0") int rev,
            @RequestParam(defaultValue = "64") int size
    ) {
        authing.space().ensure(SpaceAccess.VIEW, id);
        return AvatarHttp.derived(avatars, AvatarOwner.PROJECT_SPACE, id, rev, size);
    }

    @Permissions.BasicUser
    @Operation(description = "Returns project space avatar original.")
    @GetMapping("/original")
    @ApiResponse(responseCode = "200", description = "Binary original avatar image")
    @ApiResponse(responseCode = "404", description = "Avatar not found, or caller has no access")
    public ResponseEntity<byte[]> original(@EcmaSafeId @PathVariable Long id) {
        authing.space().ensure(SpaceAccess.MANAGE_SETTINGS, id);
        return AvatarHttp.original(avatars, AvatarOwner.PROJECT_SPACE, id);
    }

    @Permissions.BasicUser
    @Operation(description = "Returns project space avatar meta.")
    @GetMapping(path = "/meta", produces = MediaType.APPLICATION_JSON_VALUE)
    public IResponse<AvatarMeta> meta(@EcmaSafeId @PathVariable Long id) {
        authing.space().ensure(SpaceAccess.MANAGE_SETTINGS, id);
        return ok(
                avatars.meta(AvatarOwner.PROJECT_SPACE, id)
        );
    }
}
