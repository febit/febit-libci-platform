/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.console.model.ref.GitRefFilter;
import org.febit.libci.platform.console.repository.dao.GitRefDao;
import org.febit.libci.platform.jmodel.po.GitRefPO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitRefRepoTest {

    @Mock
    private GitRefDao dao;

    @InjectMocks
    private GitRefRepo repo;

    @Test
    void listReplacesANullFilterWithAnEmptyOne() {
        when(dao.listBy(any(GitRefFilter.class), eq(100))).thenReturn(List.of());
        var captor = ArgumentCaptor.forClass(GitRefFilter.class);

        repo.list(null, 100);

        verify(dao).listBy(captor.capture(), eq(100));
        assertThat(captor.getValue()).isNotNull();
    }

    @Test
    void listReturnsEmptyWhenNothingMatches() {
        when(dao.listBy(any(GitRefFilter.class), eq(100))).thenReturn(List.of());

        assertThat(repo.list(new GitRefFilter(), 100)).isEmpty();
    }

    @Test
    void listReturnsOnePoPerRow() {
        var po = new GitRefPO();
        po.setName("main");
        when(dao.listBy(any(GitRefFilter.class), eq(100))).thenReturn(List.of(po, po));

        assertThat(repo.list(new GitRefFilter(), 100)).containsExactly(po, po);
    }
}
