/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.store;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RelationStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.domain.stub.StageStub;

import static org.assertj.core.api.Assertions.assertThat;

class KeysTest {

    @Test
    void pipelineKeyLayout() {
        assertThat(Keys.Schemas.PIPELINE.format(PipelineStub.of(7L)))
                .isEqualTo("/running/pipelines/7");
        assertThat(Keys.Schemas.PIPELINE_CLEANUP.format(PipelineStub.of(7L)))
                .isEqualTo("/running/pipelines/7/cleanup");
    }

    @Test
    void stageKeyLayout() {
        assertThat(Keys.Schemas.STAGE.format(StageStub.of(PipelineStub.of(7L), 3)))
                .isEqualTo("/running/stages/7/stage/3");
    }

    @Test
    void jobKeyLayoutWithHeartbeat() {
        var job = JobStub.of(7L, 3, 9);
        assertThat(Keys.Schemas.JOB.format(job))
                .isEqualTo("/running/jobs/7/stage/3/job/9");
        assertThat(Keys.Schemas.JOB_HEARTBEAT.format(job))
                .isEqualTo("/running/jobs/7/stage/3/job/9/heartbeat");
    }

    @Test
    void runnerHeartbeatLayout() {
        assertThat(Keys.Schemas.RUNNER_HEARTBEAT.format(RunnerStub.of(5L)))
                .isEqualTo("/running/runners/5/heartbeat");
    }

    @Test
    void relationKeyLayout() {
        assertThat(Keys.Schemas.RELATION.format(new RelationStub(7L, 3, 2)))
                .isEqualTo("/running/relations/7/3/2");
    }

    @Test
    void holdoutJobKeyLayout() {
        assertThat(Keys.Schemas.HOLDOUT_JOB.format(JobStub.of(7L, 3, 9)))
                .isEqualTo("/holdouts/jobs/7/stage/3/job/9");
    }

    @Test
    void jobKeyRoundTripsViaParse() {
        var key = Keys.Schemas.JOB.format(JobStub.of(7L, 3, 9));
        assertThat(Keys.Schemas.JOB.parse(key)).isEqualTo(JobStub.of(7L, 3, 9));
    }
}
