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

import java.util.stream.Stream;

@Order(SystemInfoProvider.ORDER_RUNTIME)
@Component
public class EnvInfoProvider implements SystemInfoProvider {

    @Override
    public Stream<SystemInfoCategoryVO> categories() {
        return Stream.of(SystemInfoCategoryVO.builder()
                .key("env")
                .title("Environment")
                .sensitivity(SystemInfoSensitivity.RESTRICTED)
                .items(SystemInfoSupport.toItems(
                        System.getenv().entrySet().stream(), SystemInfoSource.ENV
                ).toList())
                .build()
        );
    }
}
