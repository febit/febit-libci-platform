/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.method.HandlerMethod;

import org.febit.libci.platform.LibciConsoleVersion;

@Configuration(proxyBeanMethods = false)
public class SpringdocConfig {

    private static final String AUTH_FAKE = "Fake-Token";
    private static final String AUTH_BEARER = "Bearer";

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("LibCI OpenAPI")
                        .version("v" + LibciConsoleVersion.version()
                                + "-" + LibciConsoleVersion.buildTime()
                        )
                )
                .components(new Components()
                        .addSecuritySchemes(AUTH_FAKE,
                                new SecurityScheme()
                                        .name(HttpHeaders.AUTHORIZATION)
                                        .in(SecurityScheme.In.HEADER)
                                        .type(SecurityScheme.Type.APIKEY)
                        )
                        .addSecuritySchemes(AUTH_BEARER,
                                new SecurityScheme()
                                        .name(HttpHeaders.AUTHORIZATION)
                                        .in(SecurityScheme.In.HEADER)
                                        .type(SecurityScheme.Type.APIKEY)
                        )
                );
    }

    @Bean
    public GroupedOpenApi openApiV1() {
        return GroupedOpenApi.builder()
                .group("v1")
                .pathsToMatch("/api/v1/**")
                .addOperationCustomizer(this::applyAuth)
                .addOperationCustomizer(this::applyDefaultResponses)
                .build();
    }

    private Operation applyAuth(Operation operation, HandlerMethod handlerMethod) {
        return operation.addSecurityItem(new SecurityRequirement()
                .addList(AUTH_FAKE)
                .addList(AUTH_BEARER)
        );
    }

    private Operation applyDefaultResponses(Operation operation, HandlerMethod handlerMethod) {
        var responses = operation.getResponses();
        if (responses == null) {
            responses = new ApiResponses();
            operation.setResponses(responses);
        }
        if (!responses.containsKey("404")) {
            responses.put("404", new ApiResponse()
                    .description("Resource not found"));
        }
        if (!responses.containsKey("403")) {
            responses.put("403", new ApiResponse()
                    .description("Caller is not permitted"));
        }
        return operation;
    }
}
