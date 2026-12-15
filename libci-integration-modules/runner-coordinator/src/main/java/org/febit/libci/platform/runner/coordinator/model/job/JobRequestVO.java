/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.job;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonValue;
import org.febit.lang.Valued;
import org.febit.lang.util.Lists;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import org.febit.libci.engine.model.spec.ArtifactsSpec;
import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.engine.var.VarsHeap;
import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
@lombok.Builder(
        builderClassName = "Builder"
)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record JobRequestVO(
        Long id,
        SecretString token,
        boolean allowGitFetch,
        JobInfo jobInfo,
        GitInfo gitInfo,
        RunnerInfo runnerInfo,
        List<Variable> variables,
        List<Step> steps,
        Image image,
        List<Image> services,
        List<Artifact> artifacts,
        List<Cache> cache,
        List<Credentials> credentials,
        List<Dependency> dependencies,
        GitlabFeatures features,
        @Nullable Map<String, Secret> secrets,
        @Nullable List<Hook> hooks,
        @Nullable PolicyOptions policyOptions,
        @Nullable SuspendOptions suspendOptions
) {
    @lombok.Getter
    @lombok.RequiredArgsConstructor
    public enum ArtifactFormat implements Valued<String> {

        DEFAULT(""),
        ZIP("zip"),
        GZIP("gzip"),
        RAW("raw"),
        ZIP_ZSTD("zipzstd"),
        TAR_ZSTD("tarzstd");

        @JsonValue
        private final String value;
    }

    @lombok.Getter
    @lombok.RequiredArgsConstructor
    public enum When implements Valued<String> {

        ON_FAILURE("on_failure"),
        ON_SUCCESS("on_success"),
        ALWAYS("always");

        @JsonValue
        private final String value;

        public static When of(ArtifactsSpec.When when) {
            return switch (when) {
                case ON_FAILURE -> ON_FAILURE;
                case ON_SUCCESS -> ON_SUCCESS;
                case ALWAYS -> ALWAYS;
            };
        }

        public static When of(JobSpec.CacheWhen when) {
            return switch (when) {
                case ON_FAILURE -> ON_FAILURE;
                case ON_SUCCESS -> ON_SUCCESS;
                case ALWAYS -> ALWAYS;
            };
        }
    }

    @lombok.Getter
    @lombok.RequiredArgsConstructor
    public enum CachePolicy implements Valued<String> {

        UNDEFINED(""),
        PULL_PUSH("pull-push"),
        PULL("pull"),
        PUSH("push");

        @JsonValue
        private final String value;

        public static CachePolicy of(JobSpec.CachePolicy policy) {
            return switch (policy) {
                case PULL -> CachePolicy.PULL;
                case PUSH -> CachePolicy.PUSH;
                case PULL_PUSH -> CachePolicy.PULL_PUSH;
            };
        }
    }

    @lombok.Getter
    @lombok.RequiredArgsConstructor
    public enum GitInfoRefType implements Valued<String> {

        BRANCH("branch"),
        TAG("tag");

        @JsonValue
        private final String value;
    }

    @lombok.Getter
    @lombok.RequiredArgsConstructor
    public enum StepName implements Valued<String> {

        RUN("run"),
        SCRIPT("script"),
        AFTER_SCRIPT("after_script");

        @JsonValue
        private final String value;
    }

    @lombok.Getter
    @lombok.RequiredArgsConstructor
    public enum HookName implements Valued<String> {

        PRE_GET_SOURCES_SCRIPT("pre_get_sources_script"),
        POST_GET_SOURCES_SCRIPT("post_get_sources_script");

        @JsonValue
        private final String value;
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Artifact(
            String name,
            boolean untracked,
            List<String> paths,
            List<String> exclude,
            When when,
            String artifactType,
            ArtifactFormat artifactFormat,
            String expireIn
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record ImageKubernetesOptions(
            @Nullable String user
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record ImageExecutorOptions(
            @Nullable ImageDockerOptions docker,
            @Nullable ImageKubernetesOptions kubernetes
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record ImageDockerOptions(
            @Nullable String platform,
            @Nullable String user
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Image(
            String name,
            @Nullable String alias,
            @Nullable List<String> command,
            @Nullable List<String> entrypoint,
            @Nullable List<Port> ports,
            @Nullable List<Variable> variables,
            // Upstream key is singular pull_policy; the runner silently ignores pull_policies
            @Nullable @JsonProperty("pull_policy") List<String> pullPolicies,
            @Nullable ImageExecutorOptions executorOpts
    ) {

        public static Image of(JobSpec.Service svc) {
            return Image.builder()
                    .name(svc.name())
                    .alias(
                            svc.alias() != null && !svc.alias().isEmpty()
                                    ? svc.alias().getFirst()
                                    : null
                    )
                    .command(svc.command())
                    .entrypoint(svc.entrypoint())
                    .build();
        }

        public static Image of(JobSpec.Image image) {
            var builder = Image.builder()
                    .name(image.name())
                    .entrypoint(image.entrypoint())
                    .pullPolicies(Lists.collect(
                            image.pullPolicy(),
                            JobSpec.ImagePullPolicy::getValue
                    ));
            var executorOpts = ImageExecutorOptions.builder();
            var docker = image.docker();
            if (docker != null) {
                executorOpts.docker(ImageDockerOptions.builder()
                        .platform(docker.platform())
                        .user(docker.user())
                        .build()
                );
            }
            var kubernetes = image.kubernetes();
            if (kubernetes != null) {
                executorOpts.kubernetes(ImageKubernetesOptions.builder()
                        .user(kubernetes.user())
                        .build()
                );
            }
            builder.executorOpts(executorOpts.build());
            return builder.build();
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record JobInfo(
            String name,
            String stage,
            Long pipelineId,
            Long projectId,
            String projectName,
            String projectFullPath,
            Long namespaceId,
            Long rootNamespaceId,
            Long organizationId,
            String instanceName,
            // Runner decodes JobInfo.instance_id into a Go string; a JSON number aborts the whole job request.
            String instanceId,
            Long userId,
            @Nullable Long scopedUserId,
            Double timeInQueueSeconds,
            String projectJobsRunningOnInstanceRunnersCount,
            Long queueSize,
            Long queueDepth
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Cache(
            String key,
            boolean untracked,
            CachePolicy policy,
            List<String> paths,
            When when,
            List<String> fallbackKeys
    ) {

        public static Cache of(JobSpec.Cache spec) {
            return Cache.builder()
                    .key(spec.key().value())
                    .untracked(spec.untracked())
                    .policy(CachePolicy.of(spec.policy()))
                    .paths(spec.paths())
                    .when(When.of(spec.when()))
                    .fallbackKeys(spec.fallbackKeys())
                    .build();
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record GitInfo(
            String repoUrl,
            String repoObjectFormat,
            String ref,
            String sha,
            String beforeSha,
            GitInfoRefType refType,
            List<String> refspecs,
            Integer depth,
            @JsonProperty("protected") @Nullable Boolean isProtected
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record GitlabFeatures(
            boolean traceSections,
            List<String> tokenMaskPrefixes,
            List<String> failureReasons,
            @Nullable Tracing tracing
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record OTELEndpoint(
            String url,
            @Nullable OTELEndpointAuth auth
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record OTELEndpointAuth(
            String type,
            @Nullable HTTPBearerGCPOIDCAuth httpBearerGcpOidc
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Tracing(
            String traceId,
            String spanParentId,
            List<OTELEndpoint> otelEndpoints
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record SuspendOptions(
            @Nullable Boolean suspendOnSuccess,
            @Nullable Boolean suspendOnFailure,
            @Nullable @JsonProperty("runtime_environment_key") String environmentKey
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record PolicyOptions(
            boolean executionPolicyJob,
            String policyName,
            @Nullable Boolean policyVariablesOverrideAllowed,
            @Nullable List<String> policyVariablesOverrideExceptions
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Credentials(
            String type,
            String url,
            String username,
            String password
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Variable(
            String key,
            String value,
            @JsonProperty("public") boolean isPublic,
            boolean file,
            boolean masked,
            boolean raw
    ) {

        public static Variable of(VarsHeap.Entry entry) {
            return of(entry, entry.meta().masked());
        }

        /**
         * @param masked final masking decision: the definition flag or a configured key pattern
         */
        public static Variable of(VarsHeap.Entry entry, boolean masked) {
            var meta = entry.meta();
            return Variable.builder()
                    .key(entry.name())
                    .value(entry.expanded())
                    .isPublic(false)
                    .file(meta.file())
                    .masked(masked)
                    .raw(true)
                    .build();
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Step(
            StepName name,
            List<String> script,
            Integer timeout,
            When when,
            boolean allowFailure
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Dependency(
            Long id,
            SecretString token,
            String name,
            DependencyArtifactsFile artifactsFile
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record DependencyArtifactsFile(
            String filename,
            Long size
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Hook(
            HookName name,
            List<String> script
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record HTTPBearerGCPOIDCAuth(
            String audience
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Port(
            @Nullable Integer number,
            @Nullable String protocol,
            @Nullable String name
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record RunnerInfo(
            Integer timeout
    ) {
    }
}
