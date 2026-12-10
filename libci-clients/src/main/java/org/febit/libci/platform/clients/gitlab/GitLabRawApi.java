/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import org.febit.libci.platform.clients.gitlab.config.EncodedPath;

@HttpExchange(value = GitLabApi.PROJECTS)
public interface GitLabRawApi {

    @GetExchange(url = "/{project}/repository/files/{filepath}/raw", accept = "*/*")
    byte[] get(
            GitLabSubject.WithProject project,
            @EncodedPath("filepath") String filepath,
            @RequestParam("ref") String ref
    );
}
