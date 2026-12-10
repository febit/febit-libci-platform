/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.GetMapping;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoVO;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.service.SystemInfoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Admin / System")
@JsonApiMapping("/api/v1/admin/system")
@lombok.RequiredArgsConstructor
public class AdminSystemInfoApi implements IBasicApi {

    private final SystemInfoService service;

    @Operation(description = "Returns service information.")
    @GetMapping("/info")
    @Permissions.Admin
    @Permissions.Maintenance
    public IResponse<SystemInfoVO> info() {
        return ok(service.info());
    }
}
