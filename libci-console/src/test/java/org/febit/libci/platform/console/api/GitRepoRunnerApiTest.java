/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.auth.PermissionAuthService;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.ResourceType;
import org.febit.libci.platform.console.assembler.RunnerAssembler;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.RunnerRepo;
import org.febit.libci.platform.console.service.RunnerTokenService;
import org.febit.libci.platform.console.service.StateService;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitRepoRunnerApiTest {

    private static final long REPO_ID = 9101L;

    @Mock
    private RunnerRepo repo;
    @Mock
    private RunnerAssembler assembler;
    @Mock
    private RunnerTokenService tokenService;
    @Mock
    private StateService stateService;
    @Mock
    private GitRepoRepo gitRepoRepo;
    @Mock
    private AppAuth auth;
    @Mock
    private AuthingCache cache;
    @Mock
    private PermissionAuthService permissionAuthService;

    private GitRepoRunnerApi api;

    @BeforeEach
    void setUp() {
        when(permissionAuthService.isAdmin(auth)).thenReturn(true);
        when(cache.resolveProjectId(ResourceType.GIT_REPO, REPO_ID)).thenReturn(7L);
        api = new GitRepoRunnerApi(
                repo,
                assembler,
                tokenService,
                new ProjectAuthing(auth, cache, permissionAuthService),
                stateService,
                gitRepoRepo
        );
    }

    @Test
    void deregisterRequiresRepoAndDeregistersItsRunners() {
        var result = api.deregister(REPO_ID);

        assertEquals(200, result.status());
        verify(cache).resolveProjectId(ResourceType.GIT_REPO, REPO_ID);
        verify(gitRepoRepo).require(REPO_ID);
        verify(repo).deregisterByRepoIds(List.of(REPO_ID));
    }
}
