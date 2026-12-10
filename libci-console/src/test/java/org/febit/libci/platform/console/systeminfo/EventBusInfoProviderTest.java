/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.bus.EventBus;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoItemVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoValueType;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.libci.platform.test.mock.GenericMocks.mockProvider;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EventBusInfoProviderTest {

    private static SystemInfoItemVO itemOf(String key, Iterable<SystemInfoItemVO> items) {
        for (var item : items) {
            if (key.equals(item.key())) {
                return item;
            }
        }
        throw new AssertionError("Missing item: " + key);
    }

    @Test
    void reportsZeroSubscribersWhenBusAbsent() {
        var busProvider = mockProvider(EventBus.class);
        when(busProvider.getIfAvailable()).thenReturn(null);

        var cat = new EventBusInfoProvider(busProvider).categories().toList().get(0);
        assertEquals("eventbus", cat.key());
        assertEquals(SystemInfoSensitivity.INTERNAL, cat.sensitivity());
        assertEquals("0", itemOf("subscriberCount", cat.items()).value());
    }

    @Test
    void listsHandlersUnderTheirEventType() {
        var busProvider = mockProvider(EventBus.class);
        EventBus bus = mock(EventBus.class);
        when(bus.subscribers()).thenReturn(Map.of(
                "AspectEvent", List.of("AspectA.onEvent", "AspectB.onEvent")
        ));
        when(busProvider.getIfAvailable()).thenReturn(bus);

        var cat = new EventBusInfoProvider(busProvider).categories().toList().get(0);
        assertEquals("eventbus", cat.key());
        assertThat(cat.items()).extracting(SystemInfoItemVO::key)
                .containsExactly("subscriberCount", "AspectEvent");
        assertEquals("2", itemOf("subscriberCount", cat.items()).value());
        var event = itemOf("AspectEvent", cat.items());
        assertEquals(SystemInfoValueType.LIST, event.valueType());
        assertEquals("AspectA.onEvent\nAspectB.onEvent", event.value());
    }
}
