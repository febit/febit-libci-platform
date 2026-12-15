/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.febit.lang.PeriodDuration;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.tabletest.junit.TableTest;

import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class JobStateOfTest {

    private static JobPlanPO plan(int iid, JobSpec spec, List<JobRelation> relations) {
        var plan = new JobPlanPO();
        plan.setIid(iid);
        var attrs = new JobAttrs();
        attrs.setRetryMax(2);
        plan.setAttrs(attrs);
        plan.setSpec(spec);
        plan.setRelations(relations);
        return plan;
    }

    private static JobAttemptPO attempt() {
        var a = new JobAttemptPO();
        a.setAttempt(1);
        a.setJobId(100L);
        a.setJobIid(1);
        a.setStageIid(2);
        a.setStatus(JobAttemptStatus.RUNNING);
        a.setCreatedAt(Instant.EPOCH);
        a.setCompletedAt(null);
        return a;
    }

    static JobSpec mockedJobSpec(JobSpec.When when, PeriodDuration startIn) {
        var spec = Mockito.mock(JobSpec.class);
        Mockito.when(spec.when()).thenReturn(when);
        Mockito.when(spec.startIn()).thenReturn(startIn);
        return spec;
    }

    @Test
    void mapsScalarFieldsAndTimestamps() {
        var s = JobState.of(plan(1, mockedJobSpec(JobSpec.When.ON_SUCCESS, null), List.of()), attempt());
        assertEquals(1, s.attempt());
        assertEquals(100L, s.jobId());
        assertEquals(1, s.jobIid());
        assertEquals(2, s.stageIid());
        assertEquals(JobAttemptStatus.RUNNING, s.status());
        assertEquals(2, s.retryMax());
        assertEquals(Instant.EPOCH, s.initiatedAt());
        assertNull(s.completedAt());
        assertEquals(RunWhen.ON_SUCCESS, s.when());
    }

    @Test
    void splitsDependenciesAndDependentsByIid() {
        var relations = List.of(
                new JobRelation(1, 2, false, false),
                new JobRelation(3, 1, false, false)
        );
        var s = JobState.of(plan(1, mockedJobSpec(JobSpec.When.ON_SUCCESS, null), relations), attempt());
        assertThat(s.dependencies()).hasSize(1);
        assertEquals(2, s.dependencies().getFirst().dependsOn());
        assertThat(s.dependents()).hasSize(1);
        assertEquals(3, s.dependents().getFirst().job());
    }

    @TableTest("""
            Scenario                | when       | startInMinutes | expectWhen | expectMinutes
            not delayed             | ON_SUCCESS |               | ON_SUCCESS |
            delayed no startIn      | DELAYED    |               | DELAYED    |
            delayed with startIn    | DELAYED    | 5             | DELAYED    | 5
            """)
    void delayDuration(JobSpec.When when, Integer startInMinutes, RunWhen expectWhen, Integer expectMinutes) {
        var startIn = startInMinutes == null ? null : PeriodDuration.of(Duration.ofMinutes(startInMinutes));
        var s = JobState.of(plan(1, mockedJobSpec(when, startIn), List.of()), attempt());
        assertThat(s.when()).as("when=%s startInMinutes=%s", when, startInMinutes).isEqualTo(expectWhen);
        assertThat(s.delayDuration()).as("when=%s startInMinutes=%s", when, startInMinutes)
                .isEqualTo(expectMinutes == null ? null : Duration.ofMinutes(expectMinutes));
    }
}
