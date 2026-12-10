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

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.console.repository.dao.StageDao;
import org.febit.libci.platform.jmodel.po.StagePO;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StageRepoTest {

    private static final UUID STAGE_ID = UUID.fromString("00000000-0000-0000-0000-0000000001c3");

    @Mock
    private AppAuth auth;
    @Mock
    private StageDao dao;

    @InjectMocks
    private StageRepo repo;

    @Test
    void findProjectIdByIdReturnsNullWhenTheRowIsGone() {
        when(dao.findProjectIdById(STAGE_ID)).thenReturn(null);

        assertThat(repo.findProjectIdById(STAGE_ID)).isNull();
    }

    @Test
    void findProjectIdByIdPassesTheOwnerThrough() {
        when(dao.findProjectIdById(STAGE_ID)).thenReturn(42L);

        assertThat(repo.findProjectIdById(STAGE_ID)).isEqualTo(42L);
    }

    @Test
    void listByPipelineIdPassesTheRowsThrough() {
        var first = new StagePO();
        var second = new StagePO();
        when(dao.listByPipelineId(10L)).thenReturn(List.of(first, second));

        assertThat(repo.listByPipelineId(10L)).containsExactly(first, second);
    }
}
