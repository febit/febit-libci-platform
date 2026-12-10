/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.auth.PermissionAuthService;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.ResourceType;
import org.febit.libci.platform.console.assembler.PipelineAssembler;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.pipeline.PipelineFilter;
import org.febit.libci.platform.console.repository.PipelineRepo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectPipelineApiTest {

    private static final long PROJECT_ID = 7L;

    @Mock
    private AppAuth auth;
    @Mock
    private AuthingCache cache;
    @Mock
    private PermissionAuthService permissionAuthService;
    @Mock
    private PipelineRepo repo;
    @Mock
    private PipelineAssembler assembler;

    private ProjectPipelineApi api;

    @BeforeEach
    void setUp() {
        when(permissionAuthService.isAdmin(any(AppAuth.class))).thenReturn(true);
        when(cache.resolveProjectId(ResourceType.PROJECT, PROJECT_ID)).thenReturn(PROJECT_ID);
        when(repo.search(any(Pagination.class), any(PipelineFilter.class))).thenReturn(Page.empty());
        api = new ProjectPipelineApi(
                new ProjectAuthing(auth, cache, permissionAuthService), repo, assembler);
    }

    @TableTest("""
            Scenario   | limit    | expectSize
            omitted    |          | 500
            negative   | -1       | 1
            zero       | 0        | 1
            oversized  | 10000000 | 500
            in range   | 20       | 20
            """)
    void listClampsTheRequestedLimit(Integer limit, int expectSize) {
        api.list(PROJECT_ID, limit, new PipelineFilter());

        assertEquals(expectSize, capturedPagination().getSize());
    }

    private Pagination capturedPagination() {
        var captor = ArgumentCaptor.forClass(Pagination.class);
        verify(repo).search(captor.capture(), any(PipelineFilter.class));
        return captor.getValue();
    }
}
