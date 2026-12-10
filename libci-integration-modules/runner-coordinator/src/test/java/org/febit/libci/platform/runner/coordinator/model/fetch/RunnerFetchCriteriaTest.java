/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.fetch;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.runner.RunnerAccessLevel;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.jmodel.po.RunnerPO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RunnerFetchCriteriaTest {

    @Test
    void fromMapsRunnerPoQualification() {
        Long repoId = 9101L;
        var po = new RunnerPO();
        po.setId(42L);
        po.setScope(RunnerScope.GIT_REPO);
        po.setProjectId(7L);
        po.setGitRepoId(repoId);
        po.setRunUntagged(true);
        po.setTimeoutMaxSec(120);
        po.setTags(List.of("linux", "docker"));
        po.setLocked(false);
        po.setEnabled(true);
        po.setAccessLevel(RunnerAccessLevel.REF_PROTECTED);

        var criteria = RunnerFetchCriteria.from(po);

        assertEquals(42L, criteria.id());
        assertTrue(criteria.refProtected());
        assertEquals(RunnerScope.GIT_REPO, criteria.scope());
        assertEquals(7L, criteria.projectId());
        assertEquals(repoId, criteria.gitRepoId());
        assertEquals(List.of("linux", "docker"), criteria.tags());
        assertTrue(criteria.runUntagged());
        assertEquals(120, criteria.timeoutMaxSec());
        assertFalse(criteria.locked());
        assertTrue(criteria.enabled());
    }

    @Test
    void fromDegradesNullAccessLevelAndCoercesNullBooleans() {
        var po = new RunnerPO();
        po.setId(1L);
        po.setScope(RunnerScope.SYSTEM);

        var criteria = RunnerFetchCriteria.from(po);

        assertThat(criteria.refProtected()).as("a null accessLevel degrades to not_protected, matching every ref").isFalse();
        assertFalse(criteria.runUntagged());
        assertFalse(criteria.locked());
        assertFalse(criteria.enabled());
        assertTrue(criteria.tags().isEmpty());
        assertNull(criteria.projectId());
        assertNull(criteria.gitRepoId());
    }
}
