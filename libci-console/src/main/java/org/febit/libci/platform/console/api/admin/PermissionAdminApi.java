/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.febit.boot.permission.PermissionItem;
import org.febit.boot.permission.PermissionManager;
import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.util.Lists;
import org.springframework.web.bind.annotation.GetMapping;

import org.febit.libci.platform.common.auth.PermissionCodes;
import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.web.JsonApiMapping;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

@Tag(name = "Admin / Permissions")
@JsonApiMapping({
        "/api/v1/admin/permissions"
})
@lombok.RequiredArgsConstructor
public class PermissionAdminApi implements IBasicApi {

    private final PermissionManager manager;

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Lists permissions.")
    @GetMapping
    public IResponse<List<String>> list() {
        var codes = Lists.collect(manager.getAllPermissionItems(), PermissionItem::code);
        return ok(PermissionCodes.accountVisible(codes));
    }

}
