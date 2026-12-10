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

import org.febit.libci.platform.console.repository.dao.JobAttemptDao;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobAttemptRepoTest {

    private static final UUID ATTEMPT_ID = UUID.fromString("00000000-0000-0000-0000-0000000001e1");

    @Mock
    private JobAttemptDao dao;

    @InjectMocks
    private JobAttemptRepo repo;

    private static JobAttemptPO attempt(long jobId, int attempt) {
        var po = new JobAttemptPO();
        po.setId(UUID.randomUUID());
        po.setJobId(jobId);
        po.setAttempt(attempt);
        return po;
    }

    @Test
    void nullableLookupsPassThroughUntouched() {
        when(dao.findProjectIdById(ATTEMPT_ID)).thenReturn(null);
        when(dao.findStatusByJobIdAndAttempt(1L, 2)).thenReturn(null);
        when(dao.findByJobIdAndAttempt(1L, 2)).thenReturn(null);

        assertThat(repo.findProjectIdById(ATTEMPT_ID)).isNull();
        assertThat(repo.findStatusByJobIdAndAttempt(1L, 2)).isNull();
        assertThat(repo.findByJobIdAndAttempt(1L, 2)).isNull();
        assertThat(repo.listLatestByPipelineId(1L)).isEmpty();
    }

    @Test
    void listByJobIdReturnsTheStoredRows() {
        var rows = List.of(attempt(1L, 1), attempt(1L, 2));
        when(dao.listByJobId(1L)).thenReturn(rows);

        assertThat(repo.listByJobId(1L)).isSameAs(rows);
    }

    @Test
    void latestByJobIdReturnsNullWhenThereIsNoAttempt() {
        when(dao.listLatestByJobIds(List.of(1L))).thenReturn(List.of());

        assertThat(repo.latestByJobId(1L)).isNull();
    }

    @Test
    void latestByJobIdReturnsTheFirstLatestAttempt() {
        var po = attempt(1L, 2);
        when(dao.listLatestByJobIds(List.of(1L))).thenReturn(List.of(po));

        assertThat(repo.latestByJobId(1L)).isSameAs(po);
    }

    @Test
    void listLatestByJobIdsReturnsEmptyMapForNoRows() {
        when(dao.listLatestByJobIds(List.of(1L))).thenReturn(List.of());

        assertThat(repo.listLatestByJobIds(List.of(1L))).isEmpty();
    }

    @Test
    void listLatestByJobIdsMapsEveryJobToItsLatestAttempt() {
        var first = attempt(1L, 2);
        var second = attempt(2L, 1);
        when(dao.listLatestByJobIds(List.of(1L, 2L))).thenReturn(List.of(first, second));

        var map = repo.listLatestByJobIds(List.of(1L, 2L));

        assertThat(map).containsOnlyKeys(1L, 2L);
        assertThat(map.get(1L)).isSameAs(first);
        assertThat(map.get(2L)).isSameAs(second);
    }
}
