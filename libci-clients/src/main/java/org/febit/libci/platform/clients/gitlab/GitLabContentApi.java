/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import org.febit.libci.platform.clients.gitlab.config.EncodedPath;
import org.febit.libci.platform.clients.gitlab.model.GitLabRepositoryFile;

@HttpExchange(
        value = GitLabApi.PROJECTS,
        accept = GitLabApi.ACCEPT_JSON
)
public interface GitLabContentApi {

    @GetExchange(url = "/{project}/repository/files/{filepath}")
    IResponse<GitLabRepositoryFile> get(
            GitLabSubject.WithProject project,
            @EncodedPath("filepath") String filepath,
            @RequestParam("ref") String ref
    );
}
