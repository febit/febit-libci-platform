/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSource;
import org.febit.libci.platform.common.systeminfo.SystemInfoProvider;
import org.febit.libci.platform.common.systeminfo.SystemInfoSupport;

import java.util.AbstractMap;
import java.util.stream.Stream;

@Order(SystemInfoProvider.ORDER_RUNTIME)
@Component
public class SysPropsInfoProvider implements SystemInfoProvider {

    @Override
    public Stream<SystemInfoCategoryVO> categories() {
        var items = SystemInfoSupport.toItems(
                System.getProperties().stringPropertyNames().stream()
                        .filter(n -> !SystemInfoSupport.JAVA_CLASS_PATH_PROP.equals(n))
                        .map(n -> new AbstractMap.SimpleImmutableEntry<>(n, System.getProperty(n))),
                SystemInfoSource.SYSTEM_PROPERTY
        ).toList();
        return Stream.of(SystemInfoCategoryVO.builder()
                .key("sysProps")
                .title("System Properties")
                .sensitivity(SystemInfoSensitivity.RESTRICTED)
                .items(items)
                .build()
        );
    }
}
