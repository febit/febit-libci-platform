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
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.GitWebhookAssembler;
import org.febit.libci.platform.console.model.git.GitWebhookAdminFilter;
import org.febit.libci.platform.console.model.git.GitWebhookAdminVO;
import org.febit.libci.platform.console.repository.GitWebhookRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Admin / Webhooks")
@Validated
@lombok.RequiredArgsConstructor
@JsonApiMapping("/api/v1/admin/webhooks")
public class WebhookAdminApi implements IBasicApi {

    private final GitWebhookRepo repo;
    private final GitWebhookAssembler assembler;

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Searches git webhooks across all projects.")
    @PostMapping("/search")
    public IResponse<Page<GitWebhookAdminVO>> search(
            Pagination page,
            @RequestBody @Valid GitWebhookAdminFilter filter
    ) {
        return ok(assembler.adminVO(repo.search(page, filter)));
    }
}
