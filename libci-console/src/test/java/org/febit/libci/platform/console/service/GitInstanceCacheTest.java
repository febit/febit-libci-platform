/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.git.GitInstanceBaseUrls;
import org.febit.libci.platform.console.repository.GitInstanceRepo;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import org.jspecify.annotations.Nullable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitInstanceCacheTest {

    private static final Long INSTANCE_ID = 9101L;

    @Mock
    private GitInstanceRepo gitInstanceRepo;

    @InjectMocks
    private GitInstanceCache cache;

    private static GitInstancePO po(@Nullable String api, @Nullable String web) {
        var po = new GitInstancePO();
        po.setId(INSTANCE_ID);
        po.setBaseUrls(new GitInstanceBaseUrls(web, api, null, null, null));
        return po;
    }

    @Test
    void apiBaseUrl_usesApiWithoutFallback() {
        when(gitInstanceRepo.require(INSTANCE_ID)).thenReturn(po(
                "https://api.example.com",
                "https://git.example.com"
        ));

        assertEquals("https://api.example.com", cache.apiBaseUrl(INSTANCE_ID));
    }

    @Test
    void webBaseUrl_usesWebWithoutFallback() {
        when(gitInstanceRepo.require(INSTANCE_ID)).thenReturn(po(
                "https://api.example.com",
                "https://git.example.com"
        ));

        assertEquals("https://git.example.com", cache.webBaseUrl(INSTANCE_ID));
    }

    @Test
    void apiBaseUrl_rejectsInstanceWithoutApiUrl() {
        when(gitInstanceRepo.require(INSTANCE_ID)).thenReturn(po(null, "https://git.example.com"));

        var ex = assertThrows(RuntimeException.class, () -> cache.apiBaseUrl(INSTANCE_ID));

        assertThat(ex).hasMessageContaining("has no api base url");
    }

    @Test
    void webBaseUrl_rejectsInstanceWithoutWebUrl() {
        when(gitInstanceRepo.require(INSTANCE_ID)).thenReturn(po("https://api.example.com", null));

        var ex = assertThrows(RuntimeException.class, () -> cache.webBaseUrl(INSTANCE_ID));

        assertThat(ex).hasMessageContaining("has no web base url");
    }
}
