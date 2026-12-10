/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoVO;
import org.febit.libci.platform.common.systeminfo.SystemInfoProvider;

@Service
@lombok.RequiredArgsConstructor
public class SystemInfoService {

    private final ObjectProvider<SystemInfoProvider> providers;

    public SystemInfoVO info() {
        return new SystemInfoVO(providers.orderedStream()
                .flatMap(SystemInfoProvider::categories)
                .toList()
        );
    }
}
