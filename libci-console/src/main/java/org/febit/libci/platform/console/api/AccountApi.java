/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.AccountAssembler;
import org.febit.libci.platform.console.model.account.AccountBriefForm;
import org.febit.libci.platform.console.model.account.AccountFilter;
import org.febit.libci.platform.console.model.account.AccountPublicVO;
import org.febit.libci.platform.console.repository.AccountRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "Accounts")
@JsonApiMapping({
        "/api/v1/accounts"
})
@lombok.RequiredArgsConstructor
public class AccountApi implements IBasicApi {

    private final AccountRepo repo;
    private final AccountAssembler assembler;

    @Permissions.BasicUser
    @Operation(description = "Returns account briefs.")
    @PostMapping("/briefs")
    public IResponse<List<AccountPublicVO>> briefs(
            @RequestBody @Valid AccountBriefForm form
    ) {
        return ok(
                assembler.publicVO(repo.briefsByIds(form.getIds()))
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Searches account.")
    @PostMapping("/search")
    public IResponse<Page<AccountPublicVO>> search(
            Pagination page,
            @RequestBody @Valid AccountFilter form
    ) {
        return ok(
                assembler.publicVO(repo.search(page, form))
        );
    }

}
