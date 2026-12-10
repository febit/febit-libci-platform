/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.job;

import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
@lombok.Builder(
        builderClassName = "Builder"
)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record Secret(
        @Nullable VaultSecret vault,
        @Nullable GCPSecretManagerSecret gcpSecretManager,
        @Nullable AzureKeyVaultSecret azureKeyVault,
        @Nullable AWSSecret awsSecretsManager,
        @Nullable GitLabSecretsManagerSecret gitlabSecretsManager,
        @Nullable Boolean file
) {
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record AWSSecret(
            String secretId,
            @Nullable String versionId,
            @Nullable String versionStage,
            @Nullable String field,
            @Nullable String region,
            @Nullable String roleArn,
            @Nullable String roleSessionName,
            @Nullable AWSServer server
    ) {
    }

    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record AWSServer(
            String region,
            @Nullable SecretString jwt,
            @Nullable String roleArn,
            @Nullable String roleSessionName
    ) {
    }

    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record AzureKeyVaultSecret(
            String name,
            @Nullable String version,
            AzureKeyVaultServer server
    ) {
    }

    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record AzureKeyVaultServer(
            String clientId,
            String tenantId,
            SecretString jwt,
            String url
    ) {
    }

    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record GCPSecretManagerSecret(
            String name,
            String version,
            GCPSecretManagerServer server
    ) {
    }

    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record GCPSecretManagerServer(
            String projectNumber,
            String workloadIdentityFederationPoolId,
            String workloadIdentityFederationProviderId,
            SecretString jwt
    ) {
    }

    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record GitLabSecretsManagerEngine(
            String name,
            String path
    ) {
    }

    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record GitLabSecretsManagerSecret(
            GitLabSecretsManagerServer server,
            GitLabSecretsManagerEngine engine,
            String path,
            String field
    ) {
    }

    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record GitLabSecretsManagerServer(
            String url,
            GitLabSecretsManagerServerInlineAuth inlineAuth
    ) {
    }

    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record GitLabSecretsManagerServerInlineAuth(
            String path,
            SecretString jwt,
            String role,
            String authMount
    ) {
    }

    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record VaultAuth(
            String name,
            String path,
            Map<String, Object> data
    ) {
    }

    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record VaultEngine(
            String name,
            String path
    ) {
    }

    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record VaultSecret(
            VaultServer server,
            VaultEngine engine,
            String path,
            String field
    ) {
    }

    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record VaultServer(
            String url,
            VaultAuth auth,
            String namespace
    ) {
    }
}
