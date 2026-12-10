/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.integration.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.febit.boot.permission.AnonymousApi;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerMethod;

import org.febit.libci.platform.LibciIntegrationVersion;
import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.runner.coordinator.config.GitlabAuthHeaders;

@Configuration(proxyBeanMethods = false)
public class SpringdocConfig {

    private static final String AUTH_WEBHOOK = "Webhook-Token";
    private static final String AUTH_JOB_TOKEN = "Job-Token";
    private static final String AUTH_RUNNER_TOKEN = "Runner-Token";

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("LibCI Integration OpenAPI")
                        .version("v" + LibciIntegrationVersion.version()
                                + "-" + LibciIntegrationVersion.buildTime()
                        )
                )
                .components(new Components()
                        .addSecuritySchemes(AUTH_WEBHOOK, apiKey(GitlabAuthHeaders.WEBHOOK_TOKEN))
                        .addSecuritySchemes(AUTH_JOB_TOKEN, apiKey(GitlabAuthHeaders.JOB_TOKEN))
                        .addSecuritySchemes(AUTH_RUNNER_TOKEN, apiKey(GitlabAuthHeaders.RUNNER_TOKEN))
                );
    }

    @Bean
    public GroupedOpenApi openApiV1() {
        return GroupedOpenApi.builder()
                .group("v1")
                .pathsToMatch("/api/v1/**")
                .addOperationCustomizer(this::applyWebhookAuth)
                .addOperationCustomizer(this::applyDefaultResponses)
                .build();
    }

    @Bean
    public GroupedOpenApi openApiV4() {
        return GroupedOpenApi.builder()
                .group("v4")
                .pathsToMatch("/api/v4/**")
                .addOperationCustomizer(this::applyRunnerAuth)
                .addOperationCustomizer(this::applyDefaultResponses)
                .build();
    }

    private static SecurityScheme apiKey(String header) {
        return new SecurityScheme()
                .name(header)
                .in(SecurityScheme.In.HEADER)
                .type(SecurityScheme.Type.APIKEY);
    }

    private Operation applyWebhookAuth(Operation operation, HandlerMethod handlerMethod) {
        return operation.addSecurityItem(new SecurityRequirement()
                .addList(AUTH_WEBHOOK)
        );
    }

    private Operation applyRunnerAuth(Operation operation, HandlerMethod handlerMethod) {
        if (isAnonymous(handlerMethod)) {
            return operation;
        }
        var jobToken = handlerMethod.hasMethodAnnotation(Permissions.RunnerJob.class);
        return operation.addSecurityItem(new SecurityRequirement()
                .addList(jobToken ? AUTH_JOB_TOKEN : AUTH_RUNNER_TOKEN)
        );
    }

    /**
     * Mirrors {@code AnnotatedMethodPermissionResolver.isAnonymous}: the method annotation wins, the declaring class
     * is the fallback, and {@code value = false} re-enables authentication instead of removing the annotation.
     */
    private static boolean isAnonymous(HandlerMethod handlerMethod) {
        var declared = handlerMethod.getMethodAnnotation(AnonymousApi.class);
        if (declared == null) {
            declared = handlerMethod.getBeanType().getAnnotation(AnonymousApi.class);
        }
        return declared != null && declared.value();
    }

    private Operation applyDefaultResponses(Operation operation, HandlerMethod handlerMethod) {
        var responses = operation.getResponses();
        if (responses == null) {
            responses = new ApiResponses();
            operation.setResponses(responses);
        }
        if (!responses.containsKey("404")) {
            responses.put("404", new ApiResponse()
                    .description("Resource not found, or caller has no access"));
        }
        if (!responses.containsKey("403")) {
            responses.put("403", new ApiResponse()
                    .description("Caller is not permitted"));
        }
        return operation;
    }
}
