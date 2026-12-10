/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.credential;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.runner.RunnerScope;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class RunnerCredentialScopeTest {

    private static final Long REPO_ID = 9101L;

    @Test
    void systemRunnerHasNoScope() {
        assertNull(RunnerCredentialScope.of(RunnerScope.SYSTEM, 42L, REPO_ID));
    }

    @Test
    void projectRunnerScopesByProject() {
        var scope = RunnerCredentialScope.of(RunnerScope.PROJECT, 42L, null);

        assertNotNull(scope);
        assertEquals(IssuedCredentialScope.PROJECT, scope.scope());
        assertEquals("42", scope.id());
    }

    @Test
    void repoRunnerScopesByGitRepo() {
        var scope = RunnerCredentialScope.of(RunnerScope.GIT_REPO, null, REPO_ID);

        assertNotNull(scope);
        assertEquals(IssuedCredentialScope.GIT_REPO, scope.scope());
        assertEquals(REPO_ID.toString(), scope.id());
    }

    @Test
    void scopedRunnerWithoutItsTargetHasNoScope() {
        assertNull(RunnerCredentialScope.of(RunnerScope.PROJECT, null, REPO_ID));
        assertNull(RunnerCredentialScope.of(RunnerScope.GIT_REPO, 42L, null));
        assertNull(RunnerCredentialScope.of(null, 42L, REPO_ID));
    }
}
