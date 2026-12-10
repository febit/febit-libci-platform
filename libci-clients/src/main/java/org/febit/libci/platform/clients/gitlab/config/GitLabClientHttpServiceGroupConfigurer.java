/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.service.registry.HttpServiceGroup;
import org.springframework.web.service.registry.ImportHttpServices;

import org.febit.libci.platform.clients.gitlab.GitLabClient;
import org.febit.libci.platform.clients.gitlab.GitLabProjectApi;

@ImportHttpServices(
        group = GitLabClient.GROUP,
        clientType = HttpServiceGroup.ClientType.REST_CLIENT,
        basePackageClasses = {
                GitLabProjectApi.class
        }
)
@Configuration
public class GitLabClientHttpServiceGroupConfigurer implements RestClientHttpServiceGroupConfigurer {

    @Override
    public void configureGroups(Groups<RestClient.Builder> all) {
        var groups = all.filterByName(GitLabClient.GROUP);
        groups.forEachProxyFactory((_, builder) -> GitLabClientConfigurer.configure(builder));
        groups.forEachClient((_, builder) -> GitLabClientConfigurer.configure(builder));
    }
}
