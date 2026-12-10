/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.artifact;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.artifact.DotenvReport;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;

import java.util.List;
import java.util.UUID;

import static org.febit.common.test.jsonpath.JsonPathAssert.assertJsonPath;

class ArtifactSerializationTest {

    @Test
    void metadata() {
        var m = ArtifactMetadata.builder()
                .size(1024L)
                .attempt(new JobAttemptStub(2L, 1, 1, 1))
                .filename("a.txt")
                .checksum("c")
                .expireIn("1h")
                .format("zip")
                .type("artifact")
                .build();
        assertJsonPath(JacksonUtils.toNamedMap(m))
                .isEqualTo("$.size", 1024L)
                .isEqualTo("$.filename", "a.txt")
                .isNotNull("$.attempt");
    }

    @Test
    void jobArtifact() {
        var dto = new JobArtifactProjection();
        dto.setId(UUID.randomUUID());
        dto.setPipelineId(2L);
        dto.setJobId(1L);
        dto.setJobIid(1);
        dto.setStageIid(1);
        dto.setAttempt(1);
        dto.setSize(1024L);
        dto.setFileName("a.txt");
        dto.setJobName("job");
        dto.setDotenvReports(List.of(new DotenvReport("p", List.of())));
        assertJsonPath(JacksonUtils.toNamedMap(dto))
                .isEqualTo("$.pipelineId", 2L)
                .isEqualTo("$.jobName", "job")
                .isNotNull("$.dotenvReports");
    }
}
