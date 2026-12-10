/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.common.rest.client.service.annotation.RequestParamForm;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PatchExchange;
import org.springframework.web.service.annotation.PostExchange;

import org.febit.libci.platform.clients.gitea.model.GiteaUser;
import org.febit.libci.platform.clients.gitea.model.GiteaUserCreateForm;
import org.febit.libci.platform.clients.gitea.model.GiteaUserFilter;
import org.febit.libci.platform.clients.gitea.model.GiteaUserPatchForm;

@HttpExchange(
        value = GiteaApi.ADMIN_USERS,
        accept = GiteaApi.ACCEPT_JSON
)
public interface GiteaAdminUserApi {

    @GetExchange
    IResponse<Page<GiteaUser>> search(
            GiteaSubject subject,
            Pagination pagination,
            @RequestParamForm GiteaUserFilter filter
    );

    @PostExchange
    IResponse<GiteaUser> create(GiteaSubject subject, @RequestBody GiteaUserCreateForm body);

    @PatchExchange(url = "/{username}")
    IResponse<GiteaUser> patch(
            GiteaSubject subject,
            @PathVariable("username") String username,
            @RequestBody GiteaUserPatchForm body
    );

    @DeleteExchange(url = "/{username}")
    IResponse<Void> delete(
            GiteaSubject subject,
            @PathVariable("username") String username,
            @RequestParam(name = "purge", required = false) Boolean purge
    );
}
