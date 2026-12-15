/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.engine.model.spec.DefaultSpec;
import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.jmodel.po.JobArtifactPO;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.runner.coordinator.model.artifact.JobArtifactProjection;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@code latest} is maintained by a statement trigger (max attempt per job), so never seed it.
 */
@RealPostgresTest
class JobAttemptDaoTest {

    private static final long PIPELINE_ID = 10L;
    private static final Long REPO_ID = 9101L;

    private static List<JobAttemptPO> seedTwoAttemptsOfJob100(JobAttemptDao dao) {
        return SeedData.insertAll(dao, """
                [{"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                  "attempt": 1, "status": "failed"},
                 {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                  "attempt": 2, "status": "success"}]
                """);
    }

    private static JobPlanPO seedPlan(JobPlanDao dao, int iid, String slug) {
        var po = new JobPlanPO();
        po.setIid(iid);
        po.setProjectId(1L);
        po.setPipelinePlanId(50L);
        po.setGitRepoId(REPO_ID);
        po.setName(slug);
        po.setSlug(slug);
        po.setStageIid(1);
        po.setStage("build");
        po.setSpec(minimalSpec(slug));
        SeedData.insert(dao, po);
        return po;
    }

    private static JobSpec minimalSpec(String name) {
        return JobSpec.builder()
                .name(name)
                .image(DefaultSpec.Defaults.IMAGE)
                .services(DefaultSpec.Defaults.SERVICES)
                .tags(DefaultSpec.Defaults.TAGS)
                .timeout(DefaultSpec.Defaults.TIMEOUT)
                .retry(DefaultSpec.Defaults.RETRY)
                .idTokens(DefaultSpec.Defaults.ID_TOKENS)
                .beforeScript(DefaultSpec.Defaults.BEFORE_SCRIPT)
                .afterScript(DefaultSpec.Defaults.AFTER_SCRIPT)
                .hooks(DefaultSpec.Defaults.HOOKS)
                .interruptible(DefaultSpec.Defaults.INTERRUPTIBLE)
                .build();
    }

    private static JobAttemptPO seedAttempt(JobAttemptDao dao, long jobId, long jobPlanId, int stageIid, int jobIid, int attempt) {
        return SeedData.insertOne(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": %d, "jobId": %d, "jobPlanId": %d, "jobIid": %d,
                 "attempt": %d, "status": "success"}
                """.formatted(stageIid, jobId, jobPlanId, jobIid, attempt));
    }

    private static JobArtifactPO seedArtifact(JobArtifactDao dao, JobAttemptPO attempt, String fileName) {
        return SeedData.insertOne(dao, """
                {"jobAttemptId": "%s", "jobAttempt": %d, "pipelineId": 10, "jobId": %d, "fileName": "%s", "size": 128}
                """.formatted(attempt.getId(), attempt.getAttempt(), attempt.getJobId(), fileName));
    }

    @Test
    void findResolvesTheAttemptByPipelineJobIidAndAttempt(JobAttemptDao dao) {
        var rows = seedTwoAttemptsOfJob100(dao);

        assertEquals(rows.get(0).getId(), dao.find(JobAttemptStub.of(JobStub.of(PIPELINE_ID, 1, 1), 1)).getId());
        assertEquals(rows.get(1).getId(), dao.find(JobAttemptStub.of(JobStub.of(PIPELINE_ID, 1, 1), 2)).getId());

        assertNull(dao.find(JobAttemptStub.of(JobStub.of(PIPELINE_ID, 1, 1), 9)));
        assertNull(dao.find(JobAttemptStub.of(JobStub.of(99L, 1, 1), 1)));
    }

    @Test
    void findByAttemptMatchesJobIdAndAttemptTogether(JobAttemptDao dao) {
        var rows = seedTwoAttemptsOfJob100(dao);

        assertEquals(rows.get(1).getId(), dao.findByAttempt(100L, 2).getId());
        assertNull(dao.findByAttempt(100L, 9));
        assertNull(dao.findByAttempt(999L, 1));
    }

    @Test
    void findStatusByAttemptReturnsTheStatusOfThatAttempt(JobAttemptDao dao) {
        seedTwoAttemptsOfJob100(dao);

        assertEquals(JobAttemptStatus.FAILED, dao.findStatusByAttempt(100L, 1));
        assertEquals(JobAttemptStatus.SUCCESS, dao.findStatusByAttempt(100L, 2));
        assertNull(dao.findStatusByAttempt(100L, 9));
        assertNull(dao.findStatusByAttempt(999L, 1));
    }

    @Test
    void listForDependencyArtifactsKeepsEarlierStagesAndNamedJobsOnlyAtLatest(JobAttemptDao dao) {
        var planDao = new JobPlanDao(dao.conf());
        var artifactDao = new JobArtifactDao(dao.conf());

        var buildPlan = seedPlan(planDao, 1, "build");
        var testPlan = seedPlan(planDao, 2, "test");
        var deployPlan = seedPlan(planDao, 3, "deploy");

        var superseded = SeedData.insertOne(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": %d, "jobIid": 1,
                 "attempt": 1, "status": "failed"}
                """.formatted(buildPlan.getId()));
        var latest100 = SeedData.insertOne(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": %d, "jobIid": 1,
                 "attempt": 2, "status": "success"}
                """.formatted(buildPlan.getId()));
        var latest200 = seedAttempt(dao, 200L, testPlan.getId(), 2, 2, 1);
        var latest300 = seedAttempt(dao, 300L, deployPlan.getId(), 3, 3, 1);

        seedArtifact(artifactDao, superseded, "superseded.zip");
        seedArtifact(artifactDao, latest100, "build.zip");
        seedArtifact(artifactDao, latest200, "test.zip");
        seedArtifact(artifactDao, latest300, "deploy.zip");

        var vos = dao.listForDependencyArtifacts(PIPELINE_ID, 3, List.of(1));

        assertThat(vos)
                .extracting(JobArtifactProjection::getFileName, JobArtifactProjection::getJobName)
                .containsExactlyInAnyOrder(tuple("build.zip", "build"), tuple("test.zip", "test"));

        var build = vos.stream().filter(v -> "build.zip".equals(v.getFileName())).findFirst().orElseThrow();
        assertEquals(latest100.getId(), build.getId());
        assertEquals(PIPELINE_ID, build.getPipelineId());
        assertEquals(100L, build.getJobId());
        assertEquals(1, build.getJobIid());
        assertEquals(1, build.getStageIid());
        assertEquals(2, build.getAttempt());
        assertEquals(128L, build.getSize());
    }

    @Test
    void listForDependencyArtifactsOnEmptyJobIidsFallsBackToTheStageLimitOnly(JobAttemptDao dao) {
        var planDao = new JobPlanDao(dao.conf());
        var artifactDao = new JobArtifactDao(dao.conf());

        var buildPlan = seedPlan(planDao, 1, "build");
        var sameStagePlan = seedPlan(planDao, 2, "deploy");

        var latest100 = seedAttempt(dao, 100L, buildPlan.getId(), 1, 1, 1);
        var latest300 = seedAttempt(dao, 300L, sameStagePlan.getId(), 3, 3, 1);

        seedArtifact(artifactDao, latest100, "build.zip");
        seedArtifact(artifactDao, latest300, "deploy.zip");

        var vos = dao.listForDependencyArtifacts(PIPELINE_ID, 3, List.of());

        assertThat(vos)
                .extracting(JobArtifactProjection::getFileName)
                .containsExactly("build.zip");
    }

    @Test
    void listForDependencyArtifactsMissesOtherPipelines(JobAttemptDao dao) {
        var planDao = new JobPlanDao(dao.conf());
        var artifactDao = new JobArtifactDao(dao.conf());

        var plan = seedPlan(planDao, 1, "build");
        var attempt = seedAttempt(dao, 100L, plan.getId(), 1, 1, 1);
        seedArtifact(artifactDao, attempt, "build.zip");

        assertThat(dao.listForDependencyArtifacts(99L, 3, List.of(1))).isEmpty();
    }
}
