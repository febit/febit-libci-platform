/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.job;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.console.model.lite.PipelinePlanLiteVO;
import org.febit.libci.platform.jmodel.po.JobPO;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class JobVOTest {

    private static JobPO job(long id) {
        var po = new JobPO();
        po.setId(id);
        po.setProjectId(2L);
        po.setGitRepoId(9101L);
        po.setPipelineId(3L);
        po.setPipelinePlanId(4L);
        po.setJobPlanId(5L);
        po.setIid(6);
        po.setCreatedAt(Instant.parse("2026-01-02T03:04:05Z"));
        return po;
    }

    private static PipelinePlanPO pipelinePlan() {
        var po = new PipelinePlanPO();
        po.setId(4L);
        po.setName("build");
        return po;
    }

    @Test
    void mapsEntity() {
        var vo = JobVO.of(job(9L));

        assertEquals(9L, vo.getId());
        assertEquals(6, vo.getIid());
        assertEquals(4L, vo.getPipelinePlanId());
        assertEquals(Instant.parse("2026-01-02T03:04:05Z"), vo.getCreatedAt());
    }

    @Test
    void serializesAssembledPipelinePlan() {
        var vo = JobVO.of(job(9L));
        vo.setPipelinePlan(PipelinePlanLiteVO.of(pipelinePlan()));

        Map<String, Object> body = JacksonUtils.toNamedMap(vo);

        assertThat(body)
                .containsKeys("id", "pipelinePlanId", "pipelinePlan");
        assertThat(body.get("pipelinePlan"))
                .asInstanceOf(InstanceOfAssertFactories.MAP)
                .containsEntry("name", "build");
    }
}
