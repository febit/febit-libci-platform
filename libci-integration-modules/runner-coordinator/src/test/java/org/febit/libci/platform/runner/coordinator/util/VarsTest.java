/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.util;

import org.febit.lang.PeriodDuration;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.engine.predefined.LibciPredefined;
import org.febit.libci.engine.predefined.Predefined;
import org.febit.libci.engine.var.VarsHeapImpl;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VarsTest {

    @Test
    void intoJobPlanInjectsJobAndSpecVars() {
        var job = new JobPlanPO();
        job.setIid(7);
        job.setName("build");
        job.setSlug("build");
        job.setStageIid(2);
        job.setMatrixIid(1);
        job.setMatrixTotal(3);
        // displayName() calls getMatrixVars().isEmpty(); default is null -> must seed an empty list.
        job.setMatrixVars(List.of());
        job.setSpec(ofMocked("build", "alpine:3", "10m"));

        var vars = VarsHeapImpl.create();
        Vars.into(vars, job, 99L);

        assertEquals("99", String.valueOf(Predefined.CI_JOB_ID.get(vars)));
        assertEquals("7", String.valueOf(LibciPredefined.LIBCI_JOB_IID.get(vars)));
        assertEquals("build", Predefined.CI_JOB_NAME.get(vars));
        assertEquals("build", Predefined.CI_JOB_GROUP_NAME.get(vars));
        assertEquals("build", Predefined.CI_JOB_NAME_SLUG.get(vars));
        assertEquals("1", String.valueOf(Predefined.CI_NODE_INDEX.get(vars)));
        assertEquals("3", String.valueOf(Predefined.CI_NODE_TOTAL.get(vars)));
        assertEquals("", Predefined.CI_JOB_URL.get(vars));
        assertEquals("build", LibciPredefined.LIBCI_JOB_SLUG.get(vars));
        assertEquals("1", String.valueOf(LibciPredefined.LIBCI_JOB_MATRIX_IID.get(vars)));
        assertEquals("3", String.valueOf(LibciPredefined.LIBCI_JOB_MATRIX_TOTAL.get(vars)));
        assertEquals("2", String.valueOf(LibciPredefined.LIBCI_STAGE_IID.get(vars)));

        assertEquals("build", Predefined.CI_JOB_STAGE.get(vars));
        assertEquals("build", LibciPredefined.LIBCI_STAGE_SLUG.get(vars));
        assertEquals("alpine:3", Predefined.CI_JOB_IMAGE.get(vars));
        assertEquals("10m", Predefined.CI_JOB_TIMEOUT.get(vars));
    }

    @Test
    void intoPipelineSetsIdentifiers() {
        var vars = VarsHeapImpl.create();
        var pipe = new PipelinePO();
        pipe.setId(10L);
        pipe.setIid(5);
        pipe.setCreatedAt(Instant.EPOCH);

        Vars.into(vars, pipe);

        assertEquals("10", String.valueOf(Predefined.CI_PIPELINE_ID.get(vars)));
        assertEquals("5", String.valueOf(Predefined.CI_PIPELINE_IID.get(vars)));
        assertEquals(Instant.EPOCH.toString(),
                String.valueOf(Predefined.CI_PIPELINE_CREATED_AT.get(vars)));
        assertEquals("", Predefined.CI_PIPELINE_URL.get(vars));
    }

    static JobSpec ofMocked(String stage, String image, String timeoutRaw) {
        var spec = Mockito.mock(JobSpec.class);
        var img = Mockito.mock(JobSpec.Image.class);
        Mockito.when(img.name()).thenReturn(image);
        Mockito.when(spec.stage()).thenReturn(stage);
        Mockito.when(spec.image()).thenReturn(img);
        var timeout = Mockito.mock(PeriodDuration.class);
        Mockito.when(timeout.getRaw()).thenReturn(timeoutRaw);
        Mockito.when(spec.timeout()).thenReturn(timeout);
        Mockito.when(spec.environment()).thenReturn(null);
        Mockito.when(spec.variables()).thenReturn(null);
        Mockito.when(spec.when()).thenReturn(JobSpec.When.ON_SUCCESS);
        Mockito.when(spec.startIn()).thenReturn(null);
        return spec;
    }
}
