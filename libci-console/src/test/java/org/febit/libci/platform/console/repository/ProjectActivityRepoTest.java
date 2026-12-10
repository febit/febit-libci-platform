/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;
import org.febit.libci.platform.common.domain.activity.ProjectActivityObjectType;
import org.febit.libci.platform.common.domain.activity.ProjectActivityType;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.operation.ActorImpl;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.common.domain.operation.OperationAction;
import org.febit.libci.platform.common.domain.operation.OperationOutcome;
import org.febit.libci.platform.console.assembler.SubjectNames;
import org.febit.libci.platform.console.model.activity.ProjectActivityFilter;
import org.febit.libci.platform.console.model.activity.data.ProjectCreatedData;
import org.febit.libci.platform.console.repository.dao.ProjectActivityDao;
import org.febit.libci.platform.jmodel.po.ProjectActivityPO;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectActivityRepoTest {

    @Mock
    private ProjectActivityDao dao;
    @Mock
    private SubjectNames subjectNames;

    @InjectMocks
    private ProjectActivityRepo repo;

    private static ProjectActivityEvent event(Actor actor) {
        return ProjectActivityEvent.builder()
                .projectId(1L)
                .eventType(ProjectActivityType.PROJECT_CREATED)
                .actor(actor)
                .objectType(ProjectActivityObjectType.PROJECT)
                .objectId("1")
                .objectLabel("p")
                .data(ProjectCreatedData.builder().name("p").visibility(Visibility.PRIVATE).build())
                .build();
    }

    private static UUID uuid(long n) {
        return new UUID(0x019a000000000000L + n, 0x8000000000000000L + n);
    }

    private static ProjectActivityPO row(UUID id) {
        var po = new ProjectActivityPO();
        po.setId(id);
        return po;
    }

    @Test
    void saveStoresTheEventFieldsAndItsDerivedColumns() {
        repo.save(event(new ActorImpl(ActorType.USER, "user:9", null)));

        var captor = forClass(ProjectActivityPO.class);
        verify(dao).insert(captor.capture());
        var po = captor.getValue();
        assertThat(po.getProjectId()).isEqualTo(1L);
        assertThat(po.getType()).isEqualTo(ProjectActivityType.PROJECT_CREATED);
        assertThat(po.getAction()).isEqualTo(OperationAction.CREATE);
        assertThat(po.getOutcome()).isEqualTo(OperationOutcome.SUCCESS);
        assertThat(po.getSeverity()).isEqualTo(ProjectActivityType.PROJECT_CREATED.severity());
        assertThat(po.getActorType()).isEqualTo(ActorType.USER);
        assertThat(po.getActorRef()).isEqualTo("user:9");
        assertThat(po.getObjectType()).isEqualTo(ProjectActivityObjectType.PROJECT);
        assertThat(po.getData()).containsKey("name");
    }

    @Test
    void saveNamesAnExternalActorByItsIdentityWithoutAnyLookup() {
        repo.save(event(new ActorImpl(ActorType.EXTERNAL, "external:octocat", null)));

        var captor = forClass(ProjectActivityPO.class);
        verify(dao).insert(captor.capture());
        assertThat(captor.getValue().getActorRef()).isEqualTo("external:octocat");
        verifyNoInteractions(subjectNames);
    }

    @Test
    void saveLeavesTheActorColumnsEmptyWithoutACaller() {
        repo.save(event(null));

        var captor = forClass(ProjectActivityPO.class);
        verify(dao).insert(captor.capture());
        var po = captor.getValue();
        assertThat(po.getActorType()).isNull();
        assertThat(po.getActorRef()).isNull();
        verifyNoInteractions(subjectNames);
    }

    @Test
    void searchSetsTheNextCursorOnlyWhenAFullPagePlusPeekComesBack() {
        var form = new ProjectActivityFilter();
        when(dao.keyset(2, form)).thenReturn(List.of(row(uuid(3)), row(uuid(2)), row(uuid(1))));

        var page = repo.search(2, form);

        assertThat(page.rows()).hasSize(2);
        assertThat(page.nextAfter()).isEqualTo(uuid(2));
    }

    @Test
    void searchLeavesTheNextCursorEmptyOnTheLastPage() {
        var form = new ProjectActivityFilter();
        when(dao.keyset(5, form)).thenReturn(List.of(row(uuid(2)), row(uuid(1))));

        assertThat(repo.search(5, form).nextAfter()).isNull();
    }

    @Test
    void dailyCountsOfSingleDayCoversWholeToday() {
        when(dao.countByDay(any(), any(), any())).thenReturn(Map.of());

        var rows = repo.dailyCounts(1L, 1);

        var fromCaptor = forClass(Instant.class);
        var toCaptor = forClass(Instant.class);
        verify(dao).countByDay(eq(1L), fromCaptor.capture(), toCaptor.capture());

        var zone = ZoneId.systemDefault();
        var from = fromCaptor.getValue();
        assertThat(from.atZone(zone).toLocalTime()).isEqualTo(LocalTime.MIDNIGHT);
        assertThat(toCaptor.getValue()).isAfter(from);
        assertThat(rows).hasSize(1);
        assertThat(new ArrayList<>(rows.keySet()).getFirst()).isEqualTo(from.atZone(zone).toLocalDate());
        assertThat(new ArrayList<>(rows.values()).getFirst()).isZero();
    }

    @Test
    void dailyCountsFillsTheWholeWindow() {
        when(dao.countByDay(any(), any(), any())).thenReturn(Map.of());

        var rows = repo.dailyCounts(1L, 7);

        var dates = new ArrayList<>(rows.keySet());
        assertThat(rows).hasSize(7);
        assertThat(dates.getFirst()).isEqualTo(dates.getLast().minusDays(6));
    }

    @Test
    void dailyCountsCoversTheHeatmapWindow() {
        when(dao.countByDay(any(), any(), any())).thenReturn(Map.of());

        assertThat(repo.dailyCounts(1L, 150)).hasSize(150);
    }

    @Test
    void dailyCountsMapsCountsOntoTheirDates() {
        var zone = ZoneId.systemDefault();
        when(dao.countByDay(any(), any(), any())).thenAnswer(invocation -> {
            Instant from = invocation.getArgument(1);
            return Map.of(from.atZone(zone).toLocalDate(), 3);
        });

        var rows = repo.dailyCounts(1L, 3);

        var counts = new ArrayList<>(rows.values());
        assertThat(rows).hasSize(3);
        assertThat(counts.getFirst()).isEqualTo(3);
        assertThat(counts.getLast()).isZero();
    }

    @Test
    void searchReturnsTheStoredActorRef() {
        var po = new ProjectActivityPO();
        po.setId(uuid(1));
        po.setActorType(ActorType.USER);
        po.setActorRef("user:7");
        var form = new ProjectActivityFilter();
        when(dao.keyset(5, form)).thenReturn(List.of(po));

        var page = repo.search(5, form);

        assertThat(page.rows()).hasSize(1);
        assertThat(page.rows().getFirst().getActorRef()).isEqualTo("user:7");
        verifyNoInteractions(subjectNames);
    }
}
