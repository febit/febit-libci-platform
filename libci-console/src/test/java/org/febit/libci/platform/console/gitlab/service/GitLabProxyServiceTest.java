/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.service;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import org.febit.libci.platform.clients.gitlab.GitLabProjectApi;
import org.febit.libci.platform.clients.gitlab.GitLabTokenType;
import org.febit.libci.platform.clients.gitlab.model.GitLabBaseSubject;
import org.febit.libci.platform.clients.gitlab.model.GitLabProject;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectFilter;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.gitlab.model.GitLabRepoSearchForm;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GitLabProxyServiceTest {

    private static final Long INSTANCE_ID = 33L;

    @Mock
    private GitLabProjectApi projectApi;
    @Mock
    private GitLabInstanceResolver instances;

    @InjectMocks
    private GitLabProxyService service;

    @Test
    void searchUsesMembershipAsCandidatePool() {
        when(instances.require(INSTANCE_ID))
                .thenReturn(new GitLabInstanceResolver.Context("https://gitlab.example", "https://gitlab.example", new GitInstancePO()));
        var project = new GitLabProject(42L, "demo", "demo", "acme/demo", "Acme / demo",
                null, null, "main", null, null, null, null, null, null, null, null, null);
        when(projectApi.search(any(GitLabBaseSubject.class), any(Pagination.class), any(GitLabProjectFilter.class)))
                .thenReturn(IResponse.ok(Page.of(1, 10, 1, List.of(project))));

        var form = new GitLabRepoSearchForm();
        form.setQ("demo");
        var page = service.searchRepositories(
                SecretString.of("delegate-token"), INSTANCE_ID, Pagination.of(1, 10), form
        );

        var captor = ArgumentCaptor.forClass(GitLabProjectFilter.class);
        verify(projectApi).search(any(GitLabBaseSubject.class), any(Pagination.class), captor.capture());
        assertEquals("demo", captor.getValue().search());
        assertTrue(captor.getValue().membership());
        assertEquals(1, page.getRows().size());
        assertEquals(42L, page.getRows().getFirst().id());
    }

    @Test
    void searchSendsDelegateTokenAsBearer() {
        when(instances.require(INSTANCE_ID))
                .thenReturn(new GitLabInstanceResolver.Context("https://gitlab.example", "https://gitlab.example", new GitInstancePO()));
        when(projectApi.search(any(GitLabBaseSubject.class), any(Pagination.class), any(GitLabProjectFilter.class)))
                .thenReturn(IResponse.ok(Page.of(1, 10, 0, List.of())));

        var form = new GitLabRepoSearchForm();
        form.setQ("demo");
        service.searchRepositories(SecretString.of("delegate-token"), INSTANCE_ID, Pagination.of(1, 10), form);

        var captor = ArgumentCaptor.forClass(GitLabBaseSubject.class);
        verify(projectApi).search(captor.capture(), any(Pagination.class), any(GitLabProjectFilter.class));
        assertEquals(GitLabTokenType.BEARER, captor.getValue().tokenType());
    }
}
