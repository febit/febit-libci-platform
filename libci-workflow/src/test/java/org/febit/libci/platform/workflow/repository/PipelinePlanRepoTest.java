/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.engine.model.plan.PipelinePlan;
import org.febit.libci.engine.var.VarOrigin;
import org.febit.libci.engine.var.VarsHeap;
import org.febit.libci.platform.common.domain.pipeline.PipelineSource;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.workflow.component.Vars;
import org.febit.libci.platform.workflow.repository.dao.PipelinePlanDao;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_REF_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_SHA;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_TITLE;
import static org.febit.libci.engine.predefined.Predefined.CI_CONFIG_PATH;
import static org.febit.libci.engine.predefined.Predefined.CI_PIPELINE_SOURCE;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_EVENT_ID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_REPO_ID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_PROJECT_ID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PipelinePlanRepoTest {

    private static final Long REPO_ID = 9101L;
    private static final String SHA = "0123456789abcdef0123456789abcdef01234567";
    private static final String CONFIG = "ci/main.yaml";
    private static final long PROJECT_ID = 5L;

    @Mock
    private PipelinePlanDao dao;

    @InjectMocks
    private PipelinePlanRepo repo;

    private static VarsHeap<?> inputs() {
        var vars = Vars.initial();
        CI_CONFIG_PATH.set(vars, CONFIG);
        CI_COMMIT_REF_NAME.set(vars, "refs/heads/main");
        CI_COMMIT_SHA.set(vars, SHA);
        CI_COMMIT_TITLE.set(vars, "Add feature");
        LIBCI_PROJECT_ID.set(vars, PROJECT_ID);
        LIBCI_EVENT_ID.set(vars, "evt-1");
        LIBCI_GIT_REPO_ID.set(vars, REPO_ID);
        CI_PIPELINE_SOURCE.set(vars, PipelineSource.PUSH.getValue());
        vars.withOrigin(VarOrigin.CUSTOM).directMulti(Map.of("MY_VAR", "value"));
        return vars;
    }

    private static PipelinePlan plan() {
        var plan = mock(PipelinePlan.class, RETURNS_DEEP_STUBS);
        when(plan.run().pipelineVars()).thenAnswer(invocation -> Vars.initial());
        when(plan.run().workflow().name()).thenReturn("Deploy");
        when(plan.stages()).thenReturn(List.of());
        when(plan.jobs()).thenReturn(List.of());
        when(plan.relations()).thenReturn(List.of());
        return plan;
    }

    @Test
    void insertIgnore_assemblesPlanRowFromInputs() {
        doAnswer(inv -> {
            inv.<PipelinePlanPO>getArgument(0).setId(99L);
            return null;
        }).when(dao).insert(any(PipelinePlanPO.class));
        var result = repo.insertIgnore(plan(), inputs());
        var po = result.plan();
        assertTrue(result.created());

        assertEquals(CONFIG, po.getEntry());
        assertEquals("refs/heads/main", po.getRef());
        assertEquals(PROJECT_ID, po.getProjectId());
        assertEquals("evt-1", po.getEventId());
        assertEquals(REPO_ID, po.getGitRepoId());
        assertEquals(SHA, po.getCommitSha());
        assertEquals("Add feature", po.getCommitTitle());
        assertEquals(PipelineSource.PUSH, po.getSource());
        assertEquals("Deploy", po.getName());
        assertEquals(0, po.getStageCount());
        assertEquals(0, po.getJobCount());
        assertNotNull(po.getOptions());
        assertNotNull(po.getCreatedAt());
        assertEquals(Map.of("MY_VAR", "value"), po.getInputs());
        assertThat(po.getDeclaredVars()).containsKey("CI");
        verify(dao).insert(po);
    }

    @Test
    void insertIgnore_storesBlankEventIdAsAbsent() {
        doAnswer(inv -> {
            inv.<PipelinePlanPO>getArgument(0).setId(99L);
            return null;
        }).when(dao).insert(any(PipelinePlanPO.class));
        var inputs = inputs();
        LIBCI_EVENT_ID.set(inputs, "  ");

        var po = repo.insertIgnore(plan(), inputs).plan();

        assertNull(po.getEventId());
    }

    @Test
    void insertIgnore_reusesTheWinningRowOnConflict() {
        var winner = new PipelinePlanPO();
        winner.setId(77L);
        when(dao.findByEventId(REPO_ID, "evt-1")).thenReturn(winner);

        var result = repo.insertIgnore(plan(), inputs());

        assertFalse(result.created());
        assertSame(winner, result.plan());
    }

    @Test
    void insertIgnore_rejectsConflictWithoutAWinner() {
        var ex = assertThrows(RuntimeException.class, () -> repo.insertIgnore(plan(), inputs()));

        assertThat(ex).hasMessageContaining("Pipeline plan conflict");
    }

    @Test
    void require_reportsMissingPlan() {
        when(dao.findById(21L)).thenReturn(null);

        var ex = assertThrows(RuntimeException.class, () -> repo.require(21L));

        assertThat(ex).hasMessageContaining("Pipeline-plan not found");
    }

    @Test
    void find_returnsNullWhenAbsent() {
        assertNull(repo.find(21L));
    }

    @Test
    void findByEventId_delegates() {
        var po = new PipelinePlanPO();
        when(dao.findByEventId(REPO_ID, "evt-1")).thenReturn(po);

        assertEquals(po, repo.findByEventId(REPO_ID, "evt-1"));
        verify(dao, never()).insert(any(PipelinePlanPO.class));
    }
}
