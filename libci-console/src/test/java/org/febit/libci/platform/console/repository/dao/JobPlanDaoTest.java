/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.engine.model.spec.DefaultSpec;
import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.engine.var.VarMeta;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.job.JobVar;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.table.TJob;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class JobPlanDaoTest {

    private static final Long REPO = 9101L;
    private static final CryptoKeyRef KEY = new CryptoKeyRef("job-plan", "1");

    private static JobPlanPO seed(JobPlanDao dao, long pipelinePlanId, int iid, String slug) {
        var po = newPlan(pipelinePlanId, iid, slug);
        SeedData.insert(dao, po);
        return po;
    }

    private static JobPlanPO newPlan(long pipelinePlanId, int iid, String slug) {
        var po = new JobPlanPO();
        po.setIid(iid);
        po.setProjectId(1L);
        po.setPipelinePlanId(pipelinePlanId);
        po.setGitRepoId(REPO);
        po.setName(slug);
        po.setSlug(slug);
        po.setStageIid(1);
        po.setStage("build");
        po.setSpec(minimalSpec());
        return po;
    }

    private static long seedJob(JobPlanDao dao, long jobPlanId) {
        var job = dao.conf().dsl().newRecord(TJob.JOB);
        job.setProjectId(1L);
        job.setGitRepoId(REPO);
        job.setPipelineId(10L);
        job.setPipelinePlanId(100L);
        job.setJobPlanId(jobPlanId);
        job.setIid(1);
        job.setName("build");
        job.insert();
        return job.getId();
    }

    private static JobSpec minimalSpec() {
        return JobSpec.builder()
                .name("build")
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

    @Test
    void listByPipelinePlanIdScopesToThatPlan(JobPlanDao dao) {
        seed(dao, 10L, 1, "build");
        seed(dao, 10L, 2, "test");
        seed(dao, 20L, 1, "other");

        assertThat(dao.listByPipelinePlanId(10L))
                .extracting(JobPlanPO::getSlug)
                .containsExactlyInAnyOrder("build", "test");
        assertThat(dao.listByPipelinePlanId(20L))
                .extracting(JobPlanPO::getSlug)
                .containsExactly("other");
        assertThat(dao.listByPipelinePlanId(99L)).isEmpty();
    }

    @Test
    void varsRoundTripKeepsMetaAndCipher(JobPlanDao dao) {
        var po = newPlan(10L, 1, "build");
        po.setVars(List.of(
                JobVar.encrypted("TOKEN", KEY, new CipherBlob("iv", "ct"), VarMeta.MASKED),
                JobVar.of("PLAIN", "p")
        ));
        po.setMatrixVars(List.of(JobVar.of("JAVA", "17")));
        SeedData.insert(dao, po);

        var reloaded = dao.findById(po.getId());
        assertThat(reloaded.getVars()).containsExactly(
                JobVar.encrypted("TOKEN", KEY, new CipherBlob("iv", "ct"), VarMeta.MASKED),
                JobVar.plain("PLAIN", "p", VarMeta.NONE)
        );
        assertThat(reloaded.getMatrixVars()).containsExactly(JobVar.of("JAVA", "17"));
    }

    @Test
    void findByIdAndProjectIdResolveTheRow(JobPlanDao dao) {
        var po = seed(dao, 10L, 1, "build");

        assertEquals("build", dao.findById(po.getId()).getSlug());
        assertEquals(1L, dao.findProjectIdById(po.getId()));

        assertNull(dao.findById(999L));
        assertNull(dao.findProjectIdById(999L));
    }

    @Test
    void findByJobIdResolvesThePlanThroughTheJobRow(JobPlanDao dao) {
        var plan = seed(dao, 10L, 1, "build");
        var jobId = seedJob(dao, plan.getId());

        assertEquals(plan.getId(), dao.findByJobId(jobId).getId());
        assertNull(dao.findByJobId(999L));
    }
}
