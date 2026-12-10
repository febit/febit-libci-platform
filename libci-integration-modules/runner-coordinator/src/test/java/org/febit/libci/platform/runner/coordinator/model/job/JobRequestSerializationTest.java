/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.job;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.security.SecretString;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.common.test.jsonpath.JsonPathAssert.assertJsonPath;
import static org.junit.jupiter.api.Assertions.assertEquals;

class JobRequestSerializationTest {

    @Test
    void requestToleratesFieldsThePlatformDoesNotUse() {
        var form = JacksonUtils.parse("""
                {"token":"t","system_id":"sys-1","last_update":"1","unknown_field":1,
                 "session":{"url":"wss://session.example","certificate":"c","authorization":"a"}}
                """, JobRequestForm.class);

        assertEquals("sys-1", form.systemId());
    }

    @Test
    void roundTrip() {
        var vo = JobRequestVO.builder()
                .id(1L)
                .token(SecretString.of("job-request-secret-token"))
                .allowGitFetch(true)
                .jobInfo(JobRequestVO.JobInfo.builder()
                        .name("j").stage("s").pipelineId(1L).projectId(1L)
                        .projectName("p").projectFullPath("g/p").namespaceId(1L)
                        .rootNamespaceId(1L).organizationId(1L).instanceName("i")
                        .instanceId("9101").userId(1L).queueSize(0L).queueDepth(0L)
                        .build())
                .gitInfo(JobRequestVO.GitInfo.builder()
                        .repoUrl("u").repoObjectFormat("sha").ref("main").sha("abc")
                        .beforeSha("def").refType(JobRequestVO.GitInfoRefType.BRANCH)
                        .refspecs(List.of()).depth(1)
                        .build())
                .runnerInfo(JobRequestVO.RunnerInfo.builder().timeout(3600).build())
                .variables(List.of()).steps(List.of())
                .image(JobRequestVO.Image.builder()
                        .name("img")
                        .pullPolicies(List.of("if-not-present"))
                        .build())
                .services(List.of()).artifacts(List.of()).cache(List.of())
                .credentials(List.of())
                .dependencies(List.of(JobRequestVO.Dependency.builder()
                        .id(90L)
                        .token(SecretString.of("dep-request-secret-token"))
                        .name("prepare")
                        .artifactsFile(JobRequestVO.DependencyArtifactsFile.builder()
                                .filename("out.zip")
                                .size(10L)
                                .build())
                        .build()))
                .features(JobRequestVO.GitlabFeatures.builder()
                        .traceSections(false).tokenMaskPrefixes(List.of())
                        .failureReasons(List.of()).build())
                .suspendOptions(JobRequestVO.SuspendOptions.builder()
                        .suspendOnSuccess(true)
                        .environmentKey("env-1")
                        .build())
                .build();
        assertJsonPath(JacksonUtils.toNamedMap(vo))
                .isEqualTo("$.allow_git_fetch", true)
                .isEqualTo("$.token", "job-request-secret-token")
                .isEqualTo("$.dependencies[0].token", "dep-request-secret-token")
                .isEqualTo("$.job_info.name", "j")
                // Runner unmarshals this into a Go string; a number fails the whole payload
                .isEqualTo("$.job_info.instance_id", "9101")
                .isEqualTo("$.git_info.repo_url", "u")
                .isEqualTo("$.image.name", "img")
                // The runner accepts only the singular pull_policy; renaming it silently disables the pull policy
                .isEqualTo("$.image.pull_policy[0]", "if-not-present")
                .isEqualTo("$.suspend_options.runtime_environment_key", "env-1");
        assertThat(vo.toString())
                .doesNotContain("job-request-secret-token")
                .doesNotContain("dep-request-secret-token")
                .contains("<redacted>");
    }

    @Test
    void protocolEnumsUseRunnerWireValues() {
        assertWireValue(JobRequestVO.ArtifactFormat.DEFAULT, JobRequestVO.ArtifactFormat.class, "\"\"");
        assertWireValue(JobRequestVO.ArtifactFormat.ZIP_ZSTD, JobRequestVO.ArtifactFormat.class, "\"zipzstd\"");
        assertWireValue(JobRequestVO.CachePolicy.UNDEFINED, JobRequestVO.CachePolicy.class, "\"\"");
        assertWireValue(JobRequestVO.CachePolicy.PULL_PUSH, JobRequestVO.CachePolicy.class, "\"pull-push\"");
        assertWireValue(JobRequestVO.StepName.AFTER_SCRIPT, JobRequestVO.StepName.class, "\"after_script\"");
        assertWireValue(JobRequestVO.HookName.PRE_GET_SOURCES_SCRIPT,
                JobRequestVO.HookName.class, "\"pre_get_sources_script\"");
        assertWireValue(JobRequestVO.GitInfoRefType.TAG, JobRequestVO.GitInfoRefType.class, "\"tag\"");
    }

    private static <T> void assertWireValue(T value, Class<T> type, String expectedJson) {
        var json = JacksonUtils.toJsonString(value);
        assertThat(json).isEqualTo(expectedJson);
        assertThat(JacksonUtils.parse(json, type)).isEqualTo(value);
    }
}
