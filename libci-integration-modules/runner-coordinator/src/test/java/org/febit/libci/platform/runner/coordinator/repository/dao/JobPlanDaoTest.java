/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.engine.model.spec.DefaultSpec;
import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.table.TJob;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@RealPostgresTest
class JobPlanDaoTest {

    private static final Long REPO_ID = 9101L;
    private static final long PLAN_ID = 50L;

    private static JobPlanPO seed(JobPlanDao dao, long pipelinePlanId, int iid, String slug) {
        var po = new JobPlanPO();
        po.setIid(iid);
        po.setProjectId(1L);
        po.setPipelinePlanId(pipelinePlanId);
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

    private static PipelinePO seedPipeline(PipelineDao pipelineDao, long planId) {
        return SeedData.insertOne(pipelineDao, """
                {"projectId": 1, "planId": %d, "iid": 1, "gitRepoId": "%s"}
                """.formatted(planId, REPO_ID));
    }

    private static long seedJob(JobPlanDao dao, long jobPlanId) {
        var job = dao.conf().dsl().newRecord(TJob.JOB);
        job.setProjectId(1L);
        job.setGitRepoId(REPO_ID);
        job.setPipelineId(1000L);
        job.setPipelinePlanId(PLAN_ID);
        job.setJobPlanId(jobPlanId);
        job.setIid(1);
        job.setName("build");
        job.insert();
        return job.getId();
    }

    @Test
    void findSpecByResolvesThroughThePipelinePlanId(JobPlanDao dao, PipelineDao pipelineDao) {
        var pipeline = seedPipeline(pipelineDao, PLAN_ID);
        seed(dao, PLAN_ID, 1, "build");
        seed(dao, PLAN_ID, 2, "test");

        assertEquals("build", dao.findSpecBy(JobStub.of(pipeline.getId(), 1, 1)).name());
        assertEquals("test", dao.findSpecBy(JobStub.of(pipeline.getId(), 1, 2)).name());
    }

    @Test
    void findSpecByMissesUnknownJobIidOrPipeline(JobPlanDao dao, PipelineDao pipelineDao) {
        var pipeline = seedPipeline(pipelineDao, PLAN_ID);
        seed(dao, PLAN_ID, 1, "build");

        assertNull(dao.findSpecBy(JobStub.of(pipeline.getId(), 1, 9)));
        assertNull(dao.findSpecBy(JobStub.of(999L, 1, 1)));
    }

    @Test
    void findByJobIdResolvesThroughTheJobRow(JobPlanDao dao) {
        var plan = seed(dao, PLAN_ID, 1, "build");
        var jobId = seedJob(dao, plan.getId());

        assertEquals(plan.getId(), dao.findByJobId(jobId).getId());
    }

    @Test
    void findByJobIdMissesUnknownJob(JobPlanDao dao) {
        seed(dao, PLAN_ID, 1, "build");

        assertNull(dao.findByJobId(999L));
    }
}
