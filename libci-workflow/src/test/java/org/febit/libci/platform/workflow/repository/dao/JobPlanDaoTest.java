/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.engine.model.spec.DefaultSpec;
import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class JobPlanDaoTest {

    private static final Long REPO_ID = 9101L;

    private static JobPlanPO seed(JobPlanDao dao, long pipelinePlanId, int iid, String slug) {
        return seed(dao, pipelinePlanId, iid, slug, null);
    }

    private static JobPlanPO seed(
            JobPlanDao dao, long pipelinePlanId, int iid, String slug, JobAttrs attrs) {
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
        po.setAttrs(attrs);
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

    @Test
    void listByIdsReturnsOnlyRequestedRows(JobPlanDao dao) {
        var build = seed(dao, 10L, 1, "build");
        var test = seed(dao, 10L, 2, "test");

        assertThat(dao.listByIds(List.of(build.getId())))
                .extracting(JobPlanPO::getSlug)
                .containsExactly("build");
        assertThat(dao.listByIds(List.of(build.getId(), test.getId()))).hasSize(2);
        assertThat(dao.listByIds(List.of(-1L))).isEmpty();
    }

    @Test
    void listByIdsOnEmptyInputReturnsEmpty(JobPlanDao dao) {
        seed(dao, 10L, 1, "build");

        assertThat(dao.listByIds(List.of())).isEmpty();
    }

    @Test
    void listByPipelinePlanIdReturnsRowsOrderedByIid(JobPlanDao dao) {
        seed(dao, 10L, 3, "deploy");
        seed(dao, 10L, 1, "build");
        seed(dao, 10L, 2, "test");
        seed(dao, 20L, 1, "other");

        assertThat(dao.listByPipelinePlanId(10L))
                .extracting(JobPlanPO::getSlug)
                .containsExactly("build", "test", "deploy");
        assertThat(dao.listByPipelinePlanId(99L)).isEmpty();
    }

    @Test
    void findOptionsByJobIdResolvesAttrsThroughTheOwningPlan(JobPlanDao dao, JobDao jobDao) {
        var attrs = new JobAttrs();
        attrs.setRetryMax(3);
        attrs.setAllowFailure(true);
        var plan = seed(dao, 10L, 1, "build", attrs);
        var job = SeedData.insertOne(jobDao, """
                {"projectId": 1, "gitRepoId": %s, "pipelineId": 10, "pipelinePlanId": 10,
                 "jobPlanId": %d, "iid": 1, "name": "build"}
                """.formatted(REPO_ID, plan.getId()));

        var found = dao.findOptionsByJobId(job.getId());

        assertEquals(3, found.getRetryMax());
        assertTrue(found.getAllowFailure());
    }

    @Test
    void findOptionsByJobIdReturnsNullWhenTheJobIsMissing(JobPlanDao dao) {
        seed(dao, 10L, 1, "build");

        assertNull(dao.findOptionsByJobId(999L));
    }
}
