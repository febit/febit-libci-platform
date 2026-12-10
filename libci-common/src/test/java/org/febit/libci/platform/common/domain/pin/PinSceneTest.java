/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.pin;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class PinSceneTest {

    @TableTest("""
            Scenario                 | scene             | projectId | expectKey                | expectProjectScoped
            dashboard                | DASHBOARD         |           | dashboard                | false
            project home             | PROJECT_HOME      |           | project-home             | true
            project home scoped      | PROJECT_HOME      | 7         | project-home:7           | true
            project dashboard        | PROJECT_DASHBOARD |           | project-home:dashboard   | true
            project dashboard scoped | PROJECT_DASHBOARD | 7         | project-home:7:dashboard | true
            """)
    void buildsKey(PinScene scene, String projectId, String expectKey, boolean expectProjectScoped) {
        var id = projectId == null ? null : Long.valueOf(projectId);
        assertThat(scene.key(id)).as("key(%s, %s)", scene, projectId).isEqualTo(expectKey);
        assertThat(scene.isProjectScoped()).as("projectScoped(%s)", scene).isEqualTo(expectProjectScoped);
    }

    @Test
    void unscopedKeyIgnoresProject() {
        assertEquals("dashboard", PinScene.DASHBOARD.key(null));
        assertEquals("dashboard", PinScene.DASHBOARD.key(7L));
    }

    @Test
    void legacySceneKeys() {
        assertEquals("dashboard/projects", PinScene.dashboardProjectsKey());
        assertEquals("projects/7/git-repos", PinScene.projectGitReposKey(7L));
    }
}
