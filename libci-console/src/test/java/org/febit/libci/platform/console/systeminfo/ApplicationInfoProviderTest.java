/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoValueType;
import org.febit.libci.platform.console.config.SiteProps;

import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ApplicationInfoProviderTest {

    @Test
    void describeResolvesFieldsAndParsesServerPort() {
        Environment env = mock(Environment.class);
        SiteProps siteProps = mock(SiteProps.class);
        when(env.getActiveProfiles()).thenReturn(new String[]{"prod", "local"});
        when(env.getProperty("server.port")).thenReturn("8080");
        when(siteProps.apiBaseUrl()).thenReturn("https://api.example.com");

        var categories = new ApplicationInfoProvider(env, siteProps).categories().toList();
        assertThat(categories).hasSize(1);
        SystemInfoCategoryVO cat = categories.get(0);
        assertEquals("application", cat.key());
        assertEquals(SystemInfoSensitivity.PUBLIC, cat.sensitivity());

        var items = cat.items().stream()
                .collect(Collectors.toMap(i -> i.key(), i -> i));
        assertEquals("8080", items.get("serverPort").value());
        assertEquals("prod\nlocal", items.get("activeProfiles").value());
        assertEquals(SystemInfoValueType.LIST, items.get("activeProfiles").valueType());
        assertEquals("https://api.example.com", items.get("apiBaseUrl").value());
        assertEquals(SystemInfoValueType.DATETIME, items.get("buildTime").valueType());
        assertEquals(SystemInfoValueType.URL, items.get("apiBaseUrl").valueType());
        assertThat(items).doesNotContainKey("name");
    }
}
