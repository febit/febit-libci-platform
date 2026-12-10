/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.job;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.security.SecretString;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.common.test.jsonpath.JsonPathAssert.assertJsonPath;

class SecretSerializationTest {

    @Test
    void vault() {
        var secret = Secret.builder()
                .vault(Secret.VaultSecret.builder()
                        .server(Secret.VaultServer.builder()
                                .url("https://vault")
                                .auth(Secret.VaultAuth.builder()
                                        .name("n").path("p").data(Map.of()).build())
                                .namespace("ns")
                                .build())
                        .engine(Secret.VaultEngine.builder().name("e").path("pp").build())
                        .path("pa").field("f")
                        .build())
                .build();
        assertJsonPath(JacksonUtils.toNamedMap(secret))
                .isNotNull("$.vault")
                .isEqualTo("$.vault.path", "pa");
    }

    @Test
    void jwtFieldsStayPlainStringsOnTheWireAndRedactInToString() {
        var jwt = "jwt-secret-value";
        var secret = Secret.builder()
                .awsSecretsManager(Secret.AWSSecret.builder()
                        .secretId("sid")
                        .server(Secret.AWSServer.builder()
                                .region("r")
                                .jwt(SecretString.of(jwt))
                                .build())
                        .build())
                .azureKeyVault(Secret.AzureKeyVaultSecret.builder()
                        .name("n")
                        .server(Secret.AzureKeyVaultServer.builder()
                                .clientId("c").tenantId("t")
                                .jwt(SecretString.of(jwt))
                                .url("https://vault")
                                .build())
                        .build())
                .gcpSecretManager(Secret.GCPSecretManagerSecret.builder()
                        .name("n").version("v")
                        .server(Secret.GCPSecretManagerServer.builder()
                                .projectNumber("p")
                                .workloadIdentityFederationPoolId("pool")
                                .workloadIdentityFederationProviderId("provider")
                                .jwt(SecretString.of(jwt))
                                .build())
                        .build())
                .gitlabSecretsManager(Secret.GitLabSecretsManagerSecret.builder()
                        .server(Secret.GitLabSecretsManagerServer.builder()
                                .url("https://gitlab")
                                .inlineAuth(Secret.GitLabSecretsManagerServerInlineAuth.builder()
                                        .path("p")
                                        .jwt(SecretString.of(jwt))
                                        .role("role")
                                        .authMount("auth")
                                        .build())
                                .build())
                        .engine(Secret.GitLabSecretsManagerEngine.builder().name("e").path("ep").build())
                        .path("pa").field("f")
                        .build())
                .build();

        assertJsonPath(JacksonUtils.toNamedMap(secret))
                .isEqualTo("$.aws_secrets_manager.server.jwt", jwt)
                .isEqualTo("$.azure_key_vault.server.jwt", jwt)
                .isEqualTo("$.gcp_secret_manager.server.jwt", jwt)
                .isEqualTo("$.gitlab_secrets_manager.server.inline_auth.jwt", jwt);
        assertThat(secret.toString())
                .doesNotContain(jwt)
                .contains("<redacted>");
    }
}
