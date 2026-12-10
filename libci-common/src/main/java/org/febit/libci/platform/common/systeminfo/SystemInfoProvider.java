/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.systeminfo;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;

import java.util.stream.Stream;

public interface SystemInfoProvider {

    int ORDER_APPLICATION = 100;
    int ORDER_RUNTIME = 200;
    int ORDER_MIDDLEWARE = 300;
    int ORDER_BUSINESS = 400;
    int ORDER_PLATFORM = 500;

    Stream<SystemInfoCategoryVO> categories();
}
