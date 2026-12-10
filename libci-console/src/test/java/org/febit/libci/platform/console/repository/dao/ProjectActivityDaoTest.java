/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.activity.ProjectActivityObjectType;
import org.febit.libci.platform.common.domain.activity.ProjectActivityType;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.common.util.Uuid7;
import org.febit.libci.platform.console.model.activity.ProjectActivityFilter;
import org.febit.libci.platform.jmodel.po.ProjectActivityPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

@RealPostgresTest
class ProjectActivityDaoTest {

    /**
     * id and created_at are application-supplied and must stay aligned (DB CHECK).
     */
    private static ProjectActivityPO row(long projectId, ProjectActivityType type,
                                         ProjectActivityObjectType objectType, Instant createdAt) {
        var po = new ProjectActivityPO();
        po.setId(Uuid7.next(createdAt));
        po.setCreatedAt(createdAt);
        po.setProjectId(projectId);
        po.setType(type);
        po.setAction(type.action());
        po.setOutcome(type.outcome());
        po.setSeverity(type.severity());
        po.setActorType(ActorType.USER);
        po.setActorRef("user:1");
        po.setObjectType(objectType);
        return po;
    }

    @Test
    void keysetProbesOneRowBeyondSize(ProjectActivityDao dao) {
        var rows = List.of(
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-01-01T00:00:01Z")),
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-01-01T00:00:02Z")),
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-01-01T00:00:03Z")),
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-01-01T00:00:04Z")),
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-01-01T00:00:05Z"))
        );
        rows.forEach(po -> SeedData.insert(dao, po));
        var ids = rows.stream().map(ProjectActivityPO::getId).toList();
        var form = new ProjectActivityFilter();
        form.setProjectId(1L);

        var feed = dao.keyset(3, form);

        assertThat(feed).extracting(ProjectActivityPO::getId)
                .containsExactlyElementsOf(ids.reversed().subList(0, 4));
    }

    @Test
    void keysetAppliesFormConditions(ProjectActivityDao dao) {
        List.of(
                row(1, ProjectActivityType.PROJECT_CREATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-01-01T00:00:01Z")),
                row(1, ProjectActivityType.PIPELINE_TRIGGERED, ProjectActivityObjectType.PIPELINE,
                        Instant.parse("2026-01-01T00:00:02Z")),
                row(2, ProjectActivityType.PROJECT_CREATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-01-01T00:00:03Z"))
        ).forEach(po -> SeedData.insert(dao, po));
        var form = new ProjectActivityFilter();
        form.setProjectId(1L);
        form.setTypes(List.of(ProjectActivityType.PROJECT_CREATED));

        var feed = dao.keyset(10, form);

        assertThat(feed).hasSize(1);
        assertEquals(1L, feed.getFirst().getProjectId());
        assertEquals(ProjectActivityType.PROJECT_CREATED, feed.getFirst().getType());
    }

    @Test
    void keysetWalksBackwardsWithBeforeId(ProjectActivityDao dao) {
        var rows = List.of(
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-01-01T00:00:01Z")),
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-01-01T00:00:02Z")),
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-01-01T00:00:03Z"))
        );
        rows.forEach(po -> SeedData.insert(dao, po));
        var ids = rows.stream().map(ProjectActivityPO::getId).toList();
        var form = new ProjectActivityFilter();
        form.setProjectId(1L);
        form.setBeforeId(ids.get(2));

        var feed = dao.keyset(10, form);

        assertThat(feed).extracting(ProjectActivityPO::getId)
                .containsExactly(ids.get(1), ids.get(0));
    }

    @Test
    void countByDayBucketsByDateWithinHalfOpenRange(ProjectActivityDao dao) {
        List.of(
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-03-01T10:00:00Z")),
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-03-01T11:00:00Z")),
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-03-02T10:00:00Z")),
                row(2, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-03-01T10:00:00Z"))
        ).forEach(po -> SeedData.insert(dao, po));

        var counts = dao.countByDay(1L,
                Instant.parse("2026-03-01T00:00:00Z"), Instant.parse("2026-03-03T00:00:00Z"));

        assertThat(counts).containsExactlyInAnyOrderEntriesOf(Map.of(
                LocalDate.of(2026, 3, 1), 2,
                LocalDate.of(2026, 3, 2), 1));

        var firstDay = dao.countByDay(1L,
                Instant.parse("2026-03-01T00:00:00Z"), Instant.parse("2026-03-02T00:00:00Z"));

        assertThat(firstDay).containsExactlyInAnyOrderEntriesOf(Map.of(LocalDate.of(2026, 3, 1), 2));
    }

    @Test
    void timeRangeFilterPrunesByIdBounds(ProjectActivityDao dao) {
        var rows = List.of(
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-01-31T23:59:59Z")),
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-02-01T00:00:00Z")),
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-02-15T00:00:00Z")),
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-03-01T00:00:00Z")),
                row(1, ProjectActivityType.PROJECT_UPDATED, ProjectActivityObjectType.PROJECT,
                        Instant.parse("2026-03-15T00:00:00Z"))
        );
        rows.forEach(po -> SeedData.insert(dao, po));

        var form = new ProjectActivityFilter();
        form.setProjectId(1L);
        form.setFrom(Instant.parse("2026-02-01T00:00:00Z"));
        form.setTo(Instant.parse("2026-03-01T00:00:00Z"));

        assertThat(dao.keyset(10, form)).extracting(ProjectActivityPO::getId)
                .containsExactly(rows.get(2).getId());
    }
}
