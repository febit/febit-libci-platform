/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.access;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class ProjectSpaceRoleTest {

    @TableTest("""
            Scenario                 | role       | access                 | expectAllowed
            owner views              | OWNER      | SpaceAccess.VIEW          | true
            owner manages settings   | OWNER      | SpaceAccess.MANAGE_SETTINGS | true
            owner moves space        | OWNER      | SpaceAccess.MOVE          | true
            owner creates child      | OWNER      | SpaceAccess.CREATE_CHILD  | true
            owner creates project    | OWNER      | SpaceAccess.CREATE_PROJECT | true
            maintainer manages       | MAINTAINER | SpaceAccess.MANAGE_SETTINGS | true
            maintainer cannot move   | MAINTAINER | SpaceAccess.MOVE          | false
            maintainer cannot add child | MAINTAINER | SpaceAccess.CREATE_CHILD | false
            user only views          | USER       | SpaceAccess.VIEW          | true
            user cannot create project | USER     | SpaceAccess.CREATE_PROJECT | false
            user cannot manage settings | USER     | SpaceAccess.MANAGE_SETTINGS | false
            user cannot move space   | USER       | SpaceAccess.MOVE          | false
            user cannot add child    | USER       | SpaceAccess.CREATE_CHILD  | false
            """)
    void has(String role, String access, boolean expectAllowed) {
        assertThat(ProjectSpaceRole.valueOf(role).has(accessOf(access)))
                .as("role=%s access=%s", role, access)
                .isEqualTo(expectAllowed);
    }

    @TableTest("""
            Scenario              | left       | right      | expectHigher
            owner beats maintainer | OWNER      | MAINTAINER | OWNER
            maintainer loses to owner | MAINTAINER | OWNER   | OWNER
            user loses to maintainer | USER     | MAINTAINER | MAINTAINER
            same role keeps left  | MAINTAINER | MAINTAINER | MAINTAINER
            """)
    void higher(String left, String right, String expectHigher) {
        var result = ProjectSpaceRole.higher(ProjectSpaceRole.valueOf(left), ProjectSpaceRole.valueOf(right));

        assertEquals(ProjectSpaceRole.valueOf(expectHigher), result);
    }

    @Test
    void of_matchesDeclaredNamesOnly() {
        assertEquals(ProjectSpaceRole.OWNER, ProjectSpaceRole.of("OWNER"));
        assertNull(ProjectSpaceRole.of("owner"));
        assertNull(ProjectSpaceRole.of("nobody"));
    }

    @Test
    void adminRoles_areOwnerAndMaintainer() {
        assertThat(ProjectSpaceRole.ADMIN_ROLES)
                .containsExactlyInAnyOrder(ProjectSpaceRole.OWNER, ProjectSpaceRole.MAINTAINER);
    }

    private static Access accessOf(String spec) {
        var dot = spec.indexOf('.');
        return SpaceAccess.valueOf(spec.substring(dot + 1));
    }
}
