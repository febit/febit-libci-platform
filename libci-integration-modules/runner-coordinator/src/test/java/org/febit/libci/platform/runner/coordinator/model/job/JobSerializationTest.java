/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.job;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.runner.RunnerInfo;
import org.febit.libci.platform.common.security.SecretString;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.common.test.jsonpath.JsonPathAssert.assertJsonPath;

class JobSerializationTest {

    @Test
    void request() {
        var form = JobRequestForm.builder()
                .token(SecretString.of("t"))
                .systemId("s")
                .lastUpdate("2026-10-05T00:00:00Z")
                .info(RunnerInfo.builder().name("ci").build())
                .session(new JobRequestForm.Session("https://x", "cert", "auth"))
                .build();
        assertJsonPath(JacksonUtils.toNamedMap(form))
                .isEqualTo("$.token", "t")
                .isEqualTo("$.system_id", "s")
                .isNotNull("$.info")
                .isEqualTo("$.session.url", "https://x");
    }

    @Test
    void update() {
        var form = JobUpdateForm.builder()
                .info(RunnerInfo.builder().name("ci").build())
                .token(SecretString.of("t"))
                .state(JobUpdateForm.JobState.RUNNING)
                .failureReason("boom")
                .output(JobUpdateForm.TraceOutput.builder().checksum("cs").bytesize(10L).build())
                .exitCode(1)
                .build();
        assertJsonPath(JacksonUtils.toNamedMap(form))
                .isEqualTo("$.token", "t")
                .isEqualTo("$.state", "running")
                .isEqualTo("$.exit_code", 1)
                .isNotNull("$.output");
    }

    @Test
    void tokenNeverLeaksInToString() {
        var secret = "super-secret-job-token";
        assertThat(JobRequestForm.builder().token(SecretString.of(secret)).build().toString())
                .doesNotContain(secret)
                .contains("<redacted>");
        assertThat(JobUpdateForm.builder().token(SecretString.of(secret)).build().toString())
                .doesNotContain(secret)
                .contains("<redacted>");
    }
}
