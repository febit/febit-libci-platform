/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.access;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;

class ProjectRoleTest {

    private static Access accessOf(String spec) {
        var dot = spec.indexOf('.');
        var type = spec.substring(0, dot);
        var name = spec.substring(dot + 1);
        return switch (type) {
            case "ProjectAccess" -> ProjectAccess.valueOf(name);
            case "JobAccess" -> JobAccess.valueOf(name);
            case "GitRepoAccess" -> GitRepoAccess.valueOf(name);
            case "PipelineAccess" -> PipelineAccess.valueOf(name);
            default -> throw new IllegalArgumentException(spec);
        };
    }

    @TableTest("""
            Scenario                      | role       | access                            | expectAllowed
            owner has project view        | OWNER      | ProjectAccess.VIEW                | true
            owner has delete              | OWNER      | ProjectAccess.DELETE              | true
            maintainer excludes delete    | MAINTAINER | ProjectAccess.DELETE              | false
            developer triggers pipeline   | DEVELOPER  | GitRepoAccess.TRIGGER_PIPELINE | true
            developer controls job        | DEVELOPER  | JobAccess.CONTROL                 | true
            viewer lacks job control      | VIEWER     | JobAccess.CONTROL                 | false
            viewer has project view       | VIEWER     | ProjectAccess.VIEW                | true
            viewer lacks pipeline trigger | VIEWER     | PipelineAccess.TRIGGER            | false
            """)
    void has(String role, String access, boolean expectAllowed) {
        assertThat(ProjectRole.valueOf(role).has(accessOf(access)))
                .as("role=%s access=%s", role, access)
                .isEqualTo(expectAllowed);
    }

    @Test
    void ownerIncludesAllMaintainerAccesses() {
        assertThat(ProjectRole.OWNER.getAccesses())
                .containsAll(ProjectRole.MAINTAINER.getAccesses());
    }
}
