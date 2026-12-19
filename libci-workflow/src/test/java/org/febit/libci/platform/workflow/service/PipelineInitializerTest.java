/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.engine.model.plan.PipelinePlan;
import org.febit.libci.engine.var.VarsHeap;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined;
import org.febit.libci.platform.workflow.repository.*;
import org.febit.libci.platform.workflow.support.Vars;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PipelineInitializerTest {

    private static final Long REPO_ID = 9101L;

    @Mock
    private PipelinePlanRepo planRepo;
    @Mock
    private GitCommitRepo gitCommitRepo;
    @Mock
    private JobPlanRepo jobPlanRepo;
    @Mock
    private PipelineRepo repo;
    @Mock
    private JobAttemptRepo attemptRepo;
    @Mock
    private StageRepo stageRepo;
    @Mock
    private JobRepo jobRepo;

    @InjectMocks
    private PipelineInitializer initializer;

    private static PipelinePlan plan() {
        return mock(PipelinePlan.class);
    }

    private static PipelinePlanPO poWithId(Long id) {
        var po = new PipelinePlanPO();
        po.setId(id);
        return po;
    }

    private static VarsHeap<?> varsWithRepo() {
        var vars = Vars.initial();
        LibciExtraPredefined.LIBCI_GIT_REPO_ID.set(vars, REPO_ID);
        return vars;
    }

    @Test
    void savePlan_idempotentByEventId() {
        var vars = varsWithRepo();
        LibciExtraPredefined.LIBCI_EVENT_ID.set(vars, "evt-1");
        var existing = poWithId(7L);
        when(planRepo.findByEventId(REPO_ID, "evt-1")).thenReturn(existing);

        var result = initializer.savePlan(plan(), vars);

        assertSame(existing, result.plan());
        assertFalse(result.created());
        verify(gitCommitRepo, never()).ensure(any(), any());
        verify(planRepo, never()).insertIgnore(any(), any());
        verify(jobPlanRepo, never()).create(any(), any());
    }

    @Test
    void savePlan_insertsWhenEventIdAbsent() {
        var vars = varsWithRepo();
        var stored = poWithId(99L);
        when(planRepo.insertIgnore(any(), any())).thenReturn(new PipelinePlanRepo.InsertResult(stored, true));
        when(jobPlanRepo.create(any(), any())).thenReturn(List.of());

        var result = initializer.savePlan(plan(), vars);

        assertSame(stored, result.plan());
        assertTrue(result.created());
        verify(planRepo, never()).findByEventId(any(), any());
        verify(gitCommitRepo).ensure(REPO_ID, vars);
        verify(planRepo).insertIgnore(any(), any());
        verify(jobPlanRepo).create(any(), any());
    }

    @Test
    void savePlan_insertsWhenEventIdIsBlank() {
        var vars = varsWithRepo();
        LibciExtraPredefined.LIBCI_EVENT_ID.set(vars, "  ");
        var stored = poWithId(99L);
        when(planRepo.insertIgnore(any(), any())).thenReturn(new PipelinePlanRepo.InsertResult(stored, true));
        when(jobPlanRepo.create(any(), any())).thenReturn(List.of());

        var result = initializer.savePlan(plan(), vars);

        assertSame(stored, result.plan());
        assertTrue(result.created());
        verify(planRepo, never()).findByEventId(any(), any());
        verify(gitCommitRepo).ensure(REPO_ID, vars);
    }

    @Test
    void savePlan_insertsWhenEventIdNotFound() {
        var vars = varsWithRepo();
        LibciExtraPredefined.LIBCI_EVENT_ID.set(vars, "evt-2");
        when(planRepo.findByEventId(REPO_ID, "evt-2")).thenReturn(null);
        var stored = poWithId(99L);
        when(planRepo.insertIgnore(any(), any())).thenReturn(new PipelinePlanRepo.InsertResult(stored, true));
        when(jobPlanRepo.create(any(), any())).thenReturn(List.of());

        var result = initializer.savePlan(plan(), vars);

        assertSame(stored, result.plan());
        assertTrue(result.created());
        verify(planRepo).findByEventId(REPO_ID, "evt-2");
        verify(gitCommitRepo).ensure(REPO_ID, vars);
    }

    @Test
    void savePlan_throwsOnConflict() {
        var vars = varsWithRepo();
        when(planRepo.insertIgnore(any(), any())).thenThrow(new RuntimeException("Pipeline plan conflict"));

        assertThatThrownBy(() -> initializer.savePlan(plan(), vars))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Pipeline plan conflict");

        verify(jobPlanRepo, never()).create(any(), any());
    }

    @Test
    void savePlan_reusesRowInsertedConcurrently() {
        var vars = varsWithRepo();
        LibciExtraPredefined.LIBCI_EVENT_ID.set(vars, "evt-3");
        var concurrent = poWithId(77L);
                when(planRepo.insertIgnore(any(), any())).thenReturn(new PipelinePlanRepo.InsertResult(concurrent, false));

        var result = initializer.savePlan(plan(), vars);

        assertSame(concurrent, result.plan());
        assertFalse(result.created());
        verify(jobPlanRepo, never()).create(any(), any());
    }
}
