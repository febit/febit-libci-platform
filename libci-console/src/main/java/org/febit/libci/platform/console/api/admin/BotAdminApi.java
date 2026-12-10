/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import org.febit.libci.platform.common.auth.BotTokenGenerator;
import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.auth.BotTokenVO;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Admin / Bots")
@JsonApiMapping({
        "/api/v1/admin/bots"
})
@lombok.RequiredArgsConstructor
public class BotAdminApi implements IBasicApi {

    private final BotTokenGenerator tokenGenerator;

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Issues a bot token.")
    @PostMapping(value = "/{id}/token")
    public IResponse<BotTokenVO> issueToken(
            @EcmaSafeId @PathVariable("id") Long id
    ) {
        return ok(
                tokenGenerator.forBot(id)
        );
    }
}
