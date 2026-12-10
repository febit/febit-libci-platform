/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TraitsTest {

    private static final UUID ATTEMPT_ID = UUID.fromString("1f0d0f2c-1111-4b2a-9f93-0c9a1e5d7a10");
    private static final Long REPO_ID = 9101L;

    @Test
    void fromPipelinePo() {
        var po = new PipelinePO();
        po.setId(11L);
        po.setProjectId(7L);
        po.setIid(3);

        assertEquals(new Traits.Pipeline(11L, 7L, 3), Traits.of(po));
    }

    @Test
    void fromJobAttemptPo() {
        var po = new JobAttemptPO();
        po.setId(ATTEMPT_ID);
        po.setPipelineId(11L);
        po.setJobId(21L);
        po.setAttempt(2);

        assertEquals(new Traits.JobAttempt(ATTEMPT_ID, 11L, 21L, 2), Traits.of(po));
    }

    @Test
    void fromPipelinePlanPo() {
        var po = new PipelinePlanPO();
        po.setId(31L);
        po.setGitRepoId(REPO_ID);
        po.setRef("main");
        po.setEventId("evt-1");

        assertEquals(new Traits.PipelinePlan(31L, REPO_ID, "main", "evt-1"), Traits.of(po));
    }

    @Test
    void fromJobPlanPo() {
        var po = new JobPlanPO();
        po.setId(41L);
        po.setIid(2);
        po.setPipelinePlanId(31L);
        po.setMatrixIid(5);
        po.setSlug("build");

        assertEquals(new Traits.Job(41L, 2, 31L, 5, "build"), Traits.of(po));
    }

    @Test
    void pipelinePlanEventIdIsNullable() {
        var po = new PipelinePlanPO();
        po.setId(31L);
        po.setGitRepoId(REPO_ID);
        po.setRef("main");

        assertNull(Traits.of(po).eventId());
    }
}
