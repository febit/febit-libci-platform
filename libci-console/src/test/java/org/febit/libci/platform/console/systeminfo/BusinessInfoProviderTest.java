/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.Order;
import org.springframework.util.unit.DataSize;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoItemVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSource;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoValueType;
import org.febit.libci.platform.common.systeminfo.SystemInfoProvider;
import org.febit.libci.platform.console.config.AvatarProps;
import org.febit.libci.platform.console.config.BotTokensProps;
import org.febit.libci.platform.console.config.JobTraceProps;
import org.febit.libci.platform.console.config.LocalStorageProps;
import org.febit.libci.platform.console.config.UserLoginProps;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

class BusinessInfoProviderTest {

    private static final String STORAGE_ROOT = "/var/lib/libci";
    private static final String TRACE_DIR = "/var/lib/libci/trace";
    private static final String AVATAR_DIR = "/var/lib/libci/avatar";

    private static final DataSize UPLOAD_MAX = DataSize.ofMegabytes(2);

    private static final BusinessInfoProvider PROVIDER = new BusinessInfoProvider(
            new UserLoginProps(3600, 300, "LibCI"),
            new BotTokensProps(60),
            new JobTraceProps(TRACE_DIR, 100L),
            new AvatarProps(AVATAR_DIR, UPLOAD_MAX, 1024, 256),
            new LocalStorageProps(STORAGE_ROOT)
    );

    private static Map<String, SystemInfoItemVO> itemsOf(SystemInfoCategoryVO category) {
        return category.items().stream()
                .collect(Collectors.toMap(SystemInfoItemVO::key, Function.identity()));
    }

    private static Map<String, SystemInfoCategoryVO> categoriesOf() {
        return PROVIDER.categories()
                .collect(Collectors.toMap(SystemInfoCategoryVO::key, Function.identity()));
    }

    private static String valueOf(SystemInfoCategoryVO category, String key) {
        return itemsOf(category).get(key).value();
    }

    @Test
    void exposesEveryBusinessCategoryAsInternal() {
        var categories = PROVIDER.categories().toList();

        assertThat(categories).extracting(SystemInfoCategoryVO::key).containsExactly(
                "business-tokens",
                "business-local-storage",
                "business-job-trace",
                "business-avatars"
        );
        assertThat(categories).allMatch(c -> c.sensitivity() == SystemInfoSensitivity.INTERNAL);
        assertThat(categories).allMatch(c -> c.connectivity() == null);
        assertThat(categories).allMatch(c -> !c.items().isEmpty());
    }

    @Test
    void reportsOrderBeforeOtherProviders() {
        assertEquals(
                SystemInfoProvider.ORDER_BUSINESS,
                BusinessInfoProvider.class.getAnnotation(Order.class).value()
        );
    }

    @Test
    void tokensComeFromTypedProps() {
        var tokens = categoriesOf().get("business-tokens");

        assertEquals("Tokens", tokens.title());
        assertEquals("3600", valueOf(tokens, "loginTokenExpireSeconds"));
        assertEquals("60", valueOf(tokens, "botTokenExpireSeconds"));
    }

    @Test
    void localStorageComesFromTypedProps() {
        var storage = categoriesOf().get("business-local-storage");

        assertEquals("Local Storage", storage.title());
        assertEquals(STORAGE_ROOT, valueOf(storage, "rootDir"));
    }

    @Test
    void jobTraceComesFromTypedProps() {
        var trace = categoriesOf().get("business-job-trace");

        assertEquals("Job Trace", trace.title());
        assertEquals(TRACE_DIR, valueOf(trace, "storeDir"));
        assertEquals("100", valueOf(trace, "sliceInterval"));
        assertEquals(SystemInfoValueType.DURATION, itemsOf(trace).get("sliceInterval").valueType());
    }

    @Test
    void avatarsComeFromTypedProps() {
        var avatars = categoriesOf().get("business-avatars");

        assertEquals("Avatars", avatars.title());
        assertEquals(AVATAR_DIR, valueOf(avatars, "storeDir"));
        assertEquals(String.valueOf(UPLOAD_MAX.toBytes()), valueOf(avatars, "uploadMax"));
        assertEquals(SystemInfoValueType.BYTES, itemsOf(avatars).get("uploadMax").valueType());
        assertEquals("1024", valueOf(avatars, "sourceMaxEdge"));
        assertEquals("256", valueOf(avatars, "originalMaxEdge"));
    }

    @Test
    void computedItemsAreNeverSensitive() {
        assertThat(itemsOf(categoriesOf().get("business-tokens")).values())
                .allMatch(item -> !item.sensitive())
                .allMatch(item -> item.source() == SystemInfoSource.COMPUTED);
    }
}
