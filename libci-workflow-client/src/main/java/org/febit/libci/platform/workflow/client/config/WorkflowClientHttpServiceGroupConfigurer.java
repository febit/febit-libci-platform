/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.client.config;

import org.febit.common.rest.client.StandardRestClients;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.service.registry.HttpServiceGroup;
import org.springframework.web.service.registry.ImportHttpServices;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.InternalTokenGenerator;
import org.febit.libci.platform.common.rest.RestCallLogger;
import org.febit.libci.platform.workflow.client.WfPipelineApi;

/**
 * Error responses are not turned into exceptions: endpoints wrap failures in {@code IResponse}, so the body must reach the converters.
 */
@ImportHttpServices(
        group = WorkflowClientHttpServiceGroupConfigurer.GROUP,
        clientType = HttpServiceGroup.ClientType.REST_CLIENT,
        basePackageClasses = WfPipelineApi.class
)
@EnableConfigurationProperties(WorkflowClientProps.class)
@Configuration
public class WorkflowClientHttpServiceGroupConfigurer implements RestClientHttpServiceGroupConfigurer {

    public static final String GROUP = "libci.workflow";

    private final WorkflowClientProps props;
    private final WorkflowTokenProvider tokens;

    public WorkflowClientHttpServiceGroupConfigurer(
            WorkflowClientProps props,
            ObjectProvider<InternalTokenGenerator> tokenGenerators,
            ObjectProvider<AuthTokenCodec> tokenCodecs
    ) {
        this.props = props;
        this.tokens = WorkflowTokenProvider.of(
                props,
                tokenGenerators.getIfAvailable(),
                tokenCodecs.getIfAvailable()
        );
    }

    @Override
    public void configureGroups(Groups<RestClient.Builder> groups) {
        groups.filterByName(GROUP)
                .forEachClient((_, builder) -> configure(builder));
    }

    private void configure(RestClient.Builder builder) {
        builder.baseUrl(props.baseUrl().toString());
        builder.defaultHeaders(StandardRestClients::headers);
        builder.requestInterceptor(WorkflowRequestHeadersInterceptor.of(tokens));
        builder.requestInterceptor(RestCallLogger.of("WorkflowClient"));
        builder.configureMessageConverters(converters ->
                StandardRestClients.messageConverters(converters, StandardRestClients.defaultJsonMapper())
        );
        builder.defaultStatusHandler(HttpStatusCode::isError, (request, response) -> {
        });
    }
}
