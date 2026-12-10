/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.lang.Tuple2;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import org.febit.libci.platform.clients.gitea.config.GiteaClientConfigurer;

import lombok.experimental.UtilityClass;

@UtilityClass
public class ApiTestSupport {

    public static <S> Tuple2<S, MockRestServiceServer> mockApi(Class<S> serviceType) {
        var restClientBuilder = RestClient.builder();
        GiteaClientConfigurer.configure(restClientBuilder);

        var mockServer = MockRestServiceServer.bindTo(restClientBuilder).build();
        var proxyFactoryBuilder = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(
                restClientBuilder.build()
        ));
        GiteaClientConfigurer.configure(proxyFactoryBuilder);
        var api = proxyFactoryBuilder.build().createClient(serviceType);
        return Tuple2.of(api, mockServer);
    }
}
