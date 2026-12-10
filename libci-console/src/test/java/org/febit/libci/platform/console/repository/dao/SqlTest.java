/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.jmodel.po.ProjectPO;
import org.febit.libci.platform.jmodel.table.TProject;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class SqlTest {

    private static final long ACCOUNT = 900L;

    private static ProjectPO seedProject(ProjectDao dao, long id, Visibility visibility) {
        return SeedData.insertOne(dao, """
                {"spaceId": 100, "rootSpaceId": 100, "name": "p%d", "path": "p%d", "fullPath": "p%d",
                 "visibility": "%s"}
                """.formatted(id, id, id, visibility.name()));
    }

    private static void seedMember(ProjectMemberDao dao, long projectId) {
        SeedData.insertOne(dao, """
                {"projectId": %d, "accountId": %d}
                """.formatted(projectId, ACCOUNT));
    }

    private static List<Long> visibleProjectIds(Configuration conf) {
        return conf.dsl().select(TProject.PROJECT.ID)
                .from(TProject.PROJECT)
                .where(Sql.hasProjectAccess(conf.dsl(), TProject.PROJECT.ID, ACCOUNT))
                .fetch(TProject.PROJECT.ID);
    }

    private static int applied(Configuration conf, int version) {
        return conf.dsl().select(Sql.nextApplied(DSL.val(version))).fetchOne(0, Integer.class);
    }

    private static int deleted(Configuration conf, int version) {
        return conf.dsl().select(Sql.nextDeleted(DSL.val(version))).fetchOne(0, Integer.class);
    }

    @Test
    void hasProjectAccessSeesOwnPrivatePublicAndInternalProjects(
            ProjectDao dao, ProjectMemberDao memberDao, Configuration conf) {
        var own = seedProject(dao, 1L, Visibility.PRIVATE);
        seedMember(memberDao, own.getId());
        var pub = seedProject(dao, 2L, Visibility.PUBLIC);
        var internal = seedProject(dao, 3L, Visibility.INTERNAL);
        var foreign = seedProject(dao, 4L, Visibility.PRIVATE);

        assertThat(visibleProjectIds(conf))
                .containsExactlyInAnyOrder(own.getId(), pub.getId(), internal.getId())
                .doesNotContain(foreign.getId());
    }

    @Test
    void hasProjectAccessHidesSoftDeletedPublicProject(ProjectDao dao, Configuration conf) {
        var pub = seedProject(dao, 1L, Visibility.PUBLIC);
        dao.deleteById(pub.getId(), Auths.ADMIN);

        assertThat(visibleProjectIds(conf)).doesNotContain(pub.getId());
    }

    @Test
    void hasProjectAccessHidesSoftDeletedProjectForItsMembers(
            ProjectDao dao, ProjectMemberDao memberDao, Configuration conf) {
        var own = seedProject(dao, 1L, Visibility.PRIVATE);
        seedMember(memberDao, own.getId());
        dao.deleteById(own.getId(), Auths.ADMIN);

        assertThat(visibleProjectIds(conf)).doesNotContain(own.getId());
    }

    @Test
    void nextAppliedIncrementsTheVersionAndWrapsAroundAtMaxValue(Configuration conf) {
        assertEquals(1, applied(conf, 0));
        assertEquals(6, applied(conf, 5));
        assertEquals(6, applied(conf, -5));
        assertEquals(1, applied(conf, Integer.MAX_VALUE));
    }

    @Test
    void nextDeletedDecrementsTheVersionAndWrapsAroundAtMaxValue(Configuration conf) {
        assertEquals(-1, deleted(conf, 0));
        assertEquals(-6, deleted(conf, 5));
        assertEquals(-6, deleted(conf, -5));
        assertEquals(-1, deleted(conf, Integer.MAX_VALUE));
    }
}
