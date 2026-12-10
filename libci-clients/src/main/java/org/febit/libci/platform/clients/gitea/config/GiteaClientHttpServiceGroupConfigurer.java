/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.service.registry.HttpServiceGroup;
import org.springframework.web.service.registry.ImportHttpServices;

import org.febit.libci.platform.clients.gitea.GiteaClient;
import org.febit.libci.platform.clients.gitea.GiteaRepoApi;

@ImportHttpServices(
        group = GiteaClient.GROUP,
        clientType = HttpServiceGroup.ClientType.REST_CLIENT,
        basePackageClasses = {
                GiteaRepoApi.class
        }
)
@Configuration
public class GiteaClientHttpServiceGroupConfigurer implements RestClientHttpServiceGroupConfigurer {

    @Override
    public void configureGroups(Groups<RestClient.Builder> all) {
        var groups = all.filterByName(GiteaClient.GROUP);
        groups.forEachProxyFactory((_, builder) -> GiteaClientConfigurer.configure(builder));
        groups.forEachClient((_, builder) -> GiteaClientConfigurer.configure(builder));
    }
}
