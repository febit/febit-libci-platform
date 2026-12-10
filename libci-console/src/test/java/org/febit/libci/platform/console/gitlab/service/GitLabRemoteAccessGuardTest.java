/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.service;

import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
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
import org.febit.libci.platform.clients.gitlab.model.GitLabAccessLevel;
import org.febit.libci.platform.clients.gitlab.model.GitLabProject;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectSubject;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.util.GitLabErrors;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GitLabRemoteAccessGuardTest {

    private static final Long INSTANCE_ID = 33L;

    @Mock
    private GitLabProjectApi projectApi;
    @Mock
    private GitLabInstanceResolver instances;

    @InjectMocks
    private GitLabRemoteAccessGuard guard;

    @BeforeEach
    void setUp() {
        when(instances.require(INSTANCE_ID))
                .thenReturn(new GitLabInstanceResolver.Context("https://gitlab.example", "https://gitlab.example", new GitInstancePO()));
    }

    private static GitLabProject projectWith(@org.jspecify.annotations.Nullable GitLabAccessLevel direct,
                                             @org.jspecify.annotations.Nullable GitLabAccessLevel group) {
        var permissions = new GitLabProject.Permissions(
                direct == null ? null : new GitLabProject.Permissions.Access(direct),
                group == null ? null : new GitLabProject.Permissions.Access(group)
        );
        return new GitLabProject(42L, "demo", "demo", "acme/demo", "Acme / demo",
                null, null, "main", null, null, null, null, null, permissions, null, null, null);
    }

    @Test
    void acceptsDirectMaintainer() {
        when(projectApi.get(any(GitLabProjectSubject.class)))
                .thenReturn(IResponse.ok(projectWith(GitLabAccessLevel.MAINTAINER, null)));

        guard.requireMaintainer(INSTANCE_ID, SecretString.of("token"), "acme/demo");
    }

    @Test
    void requireMaintainerSendsDelegateTokenAsBearer() {
        when(projectApi.get(any(GitLabProjectSubject.class)))
                .thenReturn(IResponse.ok(projectWith(GitLabAccessLevel.MAINTAINER, null)));

        guard.requireMaintainer(INSTANCE_ID, SecretString.of("token"), "acme/demo");

        var captor = ArgumentCaptor.forClass(GitLabProjectSubject.class);
        verify(projectApi).get(captor.capture());
        assertEquals(GitLabTokenType.BEARER, captor.getValue().tokenType());
    }

    @Test
    void acceptsInheritedGroupOwner() {
        when(projectApi.get(any(GitLabProjectSubject.class)))
                .thenReturn(IResponse.ok(projectWith(GitLabAccessLevel.REPORTER, GitLabAccessLevel.OWNER)));

        guard.requireMaintainer(INSTANCE_ID, SecretString.of("token"), "acme/demo");
    }

    @Test
    void rejectsDeveloper() {
        when(projectApi.get(any(GitLabProjectSubject.class)))
                .thenReturn(IResponse.ok(projectWith(GitLabAccessLevel.DEVELOPER, null)));

        var error = assertThrows(BusinessException.class,
                () -> guard.requireMaintainer(INSTANCE_ID, SecretString.of("token"), "acme/demo"));

        assertTrue(error.getMessage().contains("Maintainer"));
    }

    @Test
    void rejectsWhenPermissionsMissing() {
        when(projectApi.get(any(GitLabProjectSubject.class)))
                .thenReturn(IResponse.ok(projectWith(null, null)));

        assertThrows(BusinessException.class,
                () -> guard.requireMaintainer(INSTANCE_ID, SecretString.of("token"), "acme/demo"));
    }

    @Test
    void mapsUpstreamFailure() {
        when(projectApi.get(any(GitLabProjectSubject.class)))
                .thenReturn(IResponse.failed(403, "FORBIDDEN", "no access"));

        var error = assertThrows(BusinessException.class,
                () -> guard.requireMaintainer(INSTANCE_ID, SecretString.of("token"), "acme/demo"));

        assertTrue(error.getCode().startsWith(GitLabErrors.CODE_PREFIX));
    }
}
