/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.bus.EventBus;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoItemVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSource;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoValueType;
import org.febit.libci.platform.common.systeminfo.SystemInfoProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@Order(SystemInfoProvider.ORDER_PLATFORM)
@Component
@lombok.RequiredArgsConstructor
public class EventBusInfoProvider implements SystemInfoProvider {

    private final ObjectProvider<EventBus> eventBusProvider;

    private static int countOf(Map<String, List<String>> subscribers) {
        return subscribers.values().stream()
                .mapToInt(List::size)
                .sum();
    }

    @Override
    public Stream<SystemInfoCategoryVO> categories() {
        var bus = eventBusProvider.getIfAvailable();
        var subscribers = bus != null ? bus.subscribers() : Map.<String, List<String>>of();
        var items = new ArrayList<SystemInfoItemVO>(subscribers.size() + 1);
        items.add(SystemInfoItemVO.of(
                "subscriberCount", countOf(subscribers),
                SystemInfoValueType.NUMBER, SystemInfoSource.COMPUTED
        ));
        for (var entry : subscribers.entrySet()) {
            items.add(SystemInfoItemVO.of(
                    entry.getKey(), entry.getValue(),
                    SystemInfoValueType.LIST, SystemInfoSource.COMPUTED
            ));
        }
        return Stream.of(SystemInfoCategoryVO.builder()
                .key("eventbus")
                .title("Event Bus")
                .sensitivity(SystemInfoSensitivity.INTERNAL)
                .items(items)
                .build()
        );
    }
}
