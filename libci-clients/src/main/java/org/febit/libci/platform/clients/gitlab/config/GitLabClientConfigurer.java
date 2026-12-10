/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.config;

import org.febit.common.rest.client.StandardRestClients;
import org.febit.common.rest.client.service.ExchangeIgnoredArgumentResolver;
import org.febit.common.rest.client.service.RequestParamFormArgumentResolver;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.converter.ByteArrayHttpMessageConverter;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.web.client.RestClient;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import org.febit.libci.platform.common.rest.RestCallLogger;

import lombok.experimental.UtilityClass;

@UtilityClass
public class GitLabClientConfigurer {

    public static void configure(HttpServiceProxyFactory.Builder builder) {

        builder.exchangeAdapterDecorator(GitLabHttpExchangeAdapter::wrap);

        builder.customArgumentResolver(RequestParamFormArgumentResolver.create(JsonMapperHolder.MAPPER));
        builder.customArgumentResolver(new GitLabSubjectArgumentResolver());
        builder.customArgumentResolver(new EncodedPathArgumentResolver());
        builder.customArgumentResolver(new GitLabPaginationArgumentResolver());
        builder.customArgumentResolver(new ExchangeIgnoredArgumentResolver());
    }

    public static void configure(RestClient.Builder builder) {
        builder.defaultHeaders(StandardRestClients::headers);
        builder.requestInterceptor(RestCallLogger.of("GitLab"));
        builder.configureMessageConverters(GitLabClientConfigurer::configure);
        builder.defaultStatusHandler(HttpStatusCode::isError, (request, response) -> {
            // Deliberately empty: error responses must reach the exchange as IResponse bodies.
        });
    }

    private static void configure(HttpMessageConverters.ClientBuilder builder) {
        builder.withJsonConverter(new JacksonJsonHttpMessageConverter(JsonMapperHolder.MAPPER));
        builder.addCustomConverter(new ByteArrayHttpMessageConverter());
    }
}
