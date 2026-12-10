/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.service;

import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.clients.gitea.GiteaRepoApi;
import org.febit.libci.platform.clients.gitea.model.GiteaRepoFilter;
import org.febit.libci.platform.clients.gitea.model.GiteaRepository;
import org.febit.libci.platform.clients.gitea.model.GiteaRepositorySearchResult;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.gitea.model.GiteaRepoSearchForm;
import org.febit.libci.platform.console.service.GitInstanceCache;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GiteaProxyServiceTest {

    private static final Long INSTANCE_ID = 9101L;

    @Mock
    private GiteaRepoApi repoApi;
    @Mock
    private GitInstanceCache cache;

    @InjectMocks
    private GiteaProxyService service;

    private GiteaRepoSearchForm formWithQ(String q) {
        var form = new GiteaRepoSearchForm();
        form.setQ(q);
        return form;
    }

    @Test
    void searchReturnsTotalFromCount() {
        when(cache.apiBaseUrl(any())).thenReturn("https://gitea.example");
        var result = new GiteaRepositorySearchResult(
                List.of(mock(GiteaRepository.class), mock(GiteaRepository.class)), 42L);
        when(repoApi.search(any(), any(), any())).thenReturn(IResponse.ok(result));

        Page<GiteaRepository> page = service.searchRepositories(
                SecretString.of("tok"), INSTANCE_ID, Pagination.of(1, 20), formWithQ("libci"));

        assertThat(page.getRows()).hasSize(2);
        assertEquals(42, page.getMeta().getTotal());
    }

    @Test
    void searchFallsBackTotalToRowSizeWhenCountIsNull() {
        when(cache.apiBaseUrl(any())).thenReturn("https://gitea.example");
        var result = new GiteaRepositorySearchResult(List.of(mock(GiteaRepository.class)), null);
        when(repoApi.search(any(), any(), any())).thenReturn(IResponse.ok(result));

        Page<GiteaRepository> page = service.searchRepositories(
                SecretString.of("tok"), INSTANCE_ID, Pagination.of(1, 20), formWithQ("libci"));

        assertThat(page.getRows()).hasSize(1);
        assertEquals(1, page.getMeta().getTotal());
    }

    @Test
    void searchPassesQueryToFilter() {
        when(cache.apiBaseUrl(any())).thenReturn("https://gitea.example");
        var captor = forClass(GiteaRepoFilter.class);
        when(repoApi.search(any(), any(), captor.capture()))
                .thenReturn(IResponse.ok(new GiteaRepositorySearchResult(List.of(), null)));

        service.searchRepositories(SecretString.of("tok"), INSTANCE_ID, Pagination.of(1, 20), formWithQ("hello"));

        assertEquals("hello", captor.getValue().q());
    }

    @Test
    void searchThrowsWhenUpstreamFails() {
        when(cache.apiBaseUrl(any())).thenReturn("https://gitea.example");
        when(repoApi.search(any(), any(), any())).thenReturn(IResponse.failed(500, "E", "boom"));

        assertThrows(BusinessException.class, () -> service.searchRepositories(
                SecretString.of("tok"), INSTANCE_ID, Pagination.of(1, 20), formWithQ("libci")));
    }
}
