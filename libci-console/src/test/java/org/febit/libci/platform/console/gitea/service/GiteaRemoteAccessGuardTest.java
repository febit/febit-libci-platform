/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.service;

import org.febit.lang.jackson.JacksonUtils;
import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import org.febit.libci.platform.clients.gitea.GiteaRepoApi;
import org.febit.libci.platform.clients.gitea.model.GiteaRepoSubject;
import org.febit.libci.platform.clients.gitea.model.GiteaRepository;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.service.GitInstanceCache;
import org.febit.libci.platform.console.util.GiteaErrors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GiteaRemoteAccessGuardTest {

    private static final Long INSTANCE_ID = 33L;

    @Mock
    private GiteaRepoApi repoApi;
    @Mock
    private GitInstanceCache cache;

    @InjectMocks
    private GiteaRemoteAccessGuard guard;

    @BeforeEach
    void setUp() {
        when(cache.apiBaseUrl(INSTANCE_ID)).thenReturn("https://gitea.example");
    }

    private static GiteaRepository repoWith(Boolean admin) {
        return JacksonUtils.parse(
                """
                {"permissions":{"admin":%s,"pull":true,"push":true}}
                """.formatted(String.valueOf(admin)),
                GiteaRepository.class
        );
    }

    @Test
    void acceptsAdmin() {
        when(repoApi.get(any(GiteaRepoSubject.class)))
                .thenReturn(IResponse.ok(repoWith(true)));

        guard.requireMaintainer(INSTANCE_ID, SecretString.of("token"), "acme/demo");
    }

    @Test
    void rejectsNonAdmin() {
        when(repoApi.get(any(GiteaRepoSubject.class)))
                .thenReturn(IResponse.ok(repoWith(false)));

        var error = assertThrows(BusinessException.class,
                () -> guard.requireMaintainer(INSTANCE_ID, SecretString.of("token"), "acme/demo"));

        assertTrue(error.getMessage().contains("Maintainer"));
    }

    @Test
    void rejectsWhenPermissionsMissing() {
        when(repoApi.get(any(GiteaRepoSubject.class)))
                .thenReturn(IResponse.ok(JacksonUtils.parse("{}", GiteaRepository.class)));

        assertThrows(BusinessException.class,
                () -> guard.requireMaintainer(INSTANCE_ID, SecretString.of("token"), "acme/demo"));
    }

    @Test
    void rejectsMalformedPath() {
        var error = assertThrows(BusinessException.class,
                () -> guard.requireMaintainer(INSTANCE_ID, SecretString.of("token"), "demo"));

        assertTrue(error.getCode().startsWith("BAD_REQUEST") || error.getMessage().contains("owner/repo"));
    }

    @Test
    void mapsUpstreamFailure() {
        when(repoApi.get(any(GiteaRepoSubject.class)))
                .thenReturn(IResponse.failed(403, "FORBIDDEN", "no access"));

        var error = assertThrows(BusinessException.class,
                () -> guard.requireMaintainer(INSTANCE_ID, SecretString.of("token"), "acme/demo"));

        assertTrue(error.getCode().startsWith(GiteaErrors.CODE_PREFIX));
    }
}
