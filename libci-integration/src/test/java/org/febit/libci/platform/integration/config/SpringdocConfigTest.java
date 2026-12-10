/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.integration.config;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.febit.boot.permission.AnonymousApi;
import org.junit.jupiter.api.Test;
import org.springframework.web.method.HandlerMethod;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.runner.coordinator.config.GitlabAuthHeaders;

import static org.assertj.core.api.Assertions.assertThat;

class SpringdocConfigTest {

    private final SpringdocConfig subject = new SpringdocConfig();

    @Test
    void webhookTokenSchemeNamesTheHeaderTheReceiverReads() {
        var schemes = subject.openApi()
                .getComponents()
                .getSecuritySchemes();

        assertThat(schemes.get("Webhook-Token").getName())
                .isEqualTo(GitlabAuthHeaders.WEBHOOK_TOKEN);
    }

    @Test
    void anonymousOperationsDeclareNoSecurity() throws NoSuchMethodException {
        assertThat(applyV4To("anonymous").getSecurity())
                .isNullOrEmpty();
    }

    @Test
    void runnerJobOperationsDeclareTheJobToken() throws NoSuchMethodException {
        assertThat(applyV4To("job").getSecurity())
                .flatExtracting(SecurityRequirement::keySet)
                .containsExactly("Job-Token");
    }

    @Test
    void runnerOperationsDeclareTheRunnerToken() throws NoSuchMethodException {
        assertThat(applyV4To("runner").getSecurity())
                .flatExtracting(SecurityRequirement::keySet)
                .containsExactly("Runner-Token");
    }

    private Operation applyV4To(String methodName) throws NoSuchMethodException {
        var method = FixtureApi.class.getDeclaredMethod(methodName);
        var handlerMethod = new HandlerMethod(new FixtureApi(), method);
        var operation = new Operation();
        subject.openApiV4()
                .getOperationCustomizers()
                .forEach(customizer -> customizer.customize(operation, handlerMethod));
        return operation;
    }

    static class FixtureApi {

        @AnonymousApi
        void anonymous() {
        }

        @Permissions.RunnerJob
        void job() {
        }

        @Permissions.Runner
        void runner() {
        }
    }
}
