/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.artifact.JobArtifactType;
import org.febit.libci.platform.console.model.artifact.JobArtifactVO;
import org.febit.libci.platform.jmodel.po.JobArtifactPO;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class JobArtifactAssemblerTest {

    private static final UUID ARTIFACT_ID = UUID.fromString("00000000-0000-0000-0000-0000000001c1");
    private static final Instant CREATED_AT = Instant.parse("2026-06-01T00:00:00Z");

    private final JobArtifactAssembler assembler = new JobArtifactAssembler();

    private static JobArtifactPO artifact() {
        var po = new JobArtifactPO();
        po.setId(ARTIFACT_ID);
        po.setJobId(100L);
        po.setJobAttempt(2);
        po.setFileName("report.log");
        po.setSize(2048L);
        po.setType("archive");
        po.setCreatedAt(CREATED_AT);
        return po;
    }

    @Test
    void voMapsTheRow() {
        var vo = assembler.vo(artifact());

        assertThat(vo.getId()).isEqualTo(ARTIFACT_ID);
        assertThat(vo.getJobId()).isEqualTo(100L);
        assertThat(vo.getAttempt()).isEqualTo(2);
        assertThat(vo.getFileName()).isEqualTo("report.log");
        assertThat(vo.getType()).isEqualTo(JobArtifactType.ARCHIVE);
        assertThat(vo.getCreatedAt()).isEqualTo(CREATED_AT);
    }

    @Test
    void voMapsEveryRow() {
        assertThat(assembler.vo(List.of(artifact())))
                .extracting(JobArtifactVO::getId, JobArtifactVO::getAttempt, JobArtifactVO::getFileName)
                .containsExactly(tuple(ARTIFACT_ID, 2, "report.log"));
    }
}
