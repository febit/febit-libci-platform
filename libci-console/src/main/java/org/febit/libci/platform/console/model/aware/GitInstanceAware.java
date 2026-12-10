/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.aware;

import org.febit.libci.platform.console.model.lite.GitInstanceLiteVO;

import org.jspecify.annotations.Nullable;


public interface GitInstanceAware {

    @Nullable
    Long getInstanceId();

    void setInstance(@Nullable GitInstanceLiteVO instance);
}
