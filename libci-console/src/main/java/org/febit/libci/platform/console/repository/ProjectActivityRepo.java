/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.lang.jackson.JacksonUtils;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.bus.OnAppEvent;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;
import org.febit.libci.platform.common.util.Millis;
import org.febit.libci.platform.common.util.Uuid7;
import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.activity.ProjectActivityFilter;
import org.febit.libci.platform.console.repository.dao.ProjectActivityDao;
import org.febit.libci.platform.jmodel.po.ProjectActivityPO;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Repository
@lombok.RequiredArgsConstructor
public class ProjectActivityRepo {

    private final ProjectActivityDao dao;

    /**
     * REQUIRES_NEW: an activity entry must commit even when the source transaction rolls back.
     */
    @OnAppEvent
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void save(ProjectActivityEvent event) {
        var po = new ProjectActivityPO();

        var now = Millis.now();
        po.setId(Uuid7.next(now));
        po.setCreatedAt(now);

        po.setProjectId(event.projectId());
        po.setType(event.eventType());
        po.setAction(event.eventType().action());
        po.setOutcome(event.eventType().outcome());
        po.setSeverity(event.eventType().severity());
        var actor = event.actor();
        if (actor != null) {
            po.setActorType(actor.type());
            po.setActorRef(actor.identifier());
            po.setSourceIp(actor.sourceIp());
        }
        po.setObjectType(event.objectType());
        po.setObjectId(event.objectId());
        po.setObjectLabel(event.objectLabel());

        po.setData(JacksonUtils.toNamedMap(event.data()));

        dao.insert(po);
    }

    public KeysetPage<ProjectActivityPO, UUID> search(int size, ProjectActivityFilter form) {
        return KeysetPage.of(dao.keyset(size, form), size, ProjectActivityPO::getId);
    }

    public Map<LocalDate, Integer> dailyCounts(Long projectId, int days) {
        var zone = ZoneId.systemDefault();
        var to = Instant.now();
        var from = to.atZone(zone).toLocalDate()
                .minusDays(days - 1L)
                .atStartOfDay(zone)
                .toInstant();
        return dailyCounts(projectId, from, to);
    }

    public Map<LocalDate, Integer> dailyCounts(Long projectId, Instant from, Instant to) {
        var counts = dao.countByDay(projectId, from, to);
        var zone = ZoneId.systemDefault();
        var days = Math.toIntExact(Duration.between(from, to).toDays()) + 1;
        var result = new LinkedHashMap<LocalDate, Integer>(days);
        for (var date = from.atZone(zone).toLocalDate();
             !date.isAfter(to.atZone(zone).toLocalDate());
             date = date.plusDays(1)) {
            result.put(date, counts.getOrDefault(date, 0));
        }
        return result;
    }

}
