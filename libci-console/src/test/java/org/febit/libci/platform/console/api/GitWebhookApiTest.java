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
import org.febit.libci.platform.console.assembler.GitEventLogAssembler;
import org.febit.libci.platform.console.assembler.GitWebhookAssembler;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.repository.GitEventLogRepo;
import org.febit.libci.platform.console.repository.GitWebhookRepo;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitWebhookApiTest {

    private static final long WEBHOOK_ID = 55L;

    @Mock
    private AppAuth auth;
    @Mock
    private AuthingCache cache;
    @Mock
    private PermissionAuthService permissionAuthService;
    @Mock
    private GitWebhookRepo repo;
    @Mock
    private GitWebhookAssembler assembler;
    @Mock
    private GitEventLogRepo eventLogRepo;
    @Mock
    private GitEventLogAssembler eventLogAssembler;

    private GitWebhookApi api;

    @BeforeEach
    void setUp() {
        when(permissionAuthService.isAdmin(auth)).thenReturn(true);
        api = new GitWebhookApi(
                new ProjectAuthing(auth, cache, permissionAuthService),
                repo,
                assembler,
                eventLogRepo,
                eventLogAssembler
        );
    }

    @Test
    void getByIdResolvesProjectFromWebhookId() {
        var po = new GitWebhookPO();
        when(cache.resolveProjectId(ResourceType.GIT_WEBHOOK, WEBHOOK_ID)).thenReturn(7L);
        when(repo.require(WEBHOOK_ID)).thenReturn(po);

        api.getById(WEBHOOK_ID);

        verify(cache).resolveProjectId(ResourceType.GIT_WEBHOOK, WEBHOOK_ID);
        verify(repo).require(WEBHOOK_ID);
        verify(assembler).vo(po);
    }
}
