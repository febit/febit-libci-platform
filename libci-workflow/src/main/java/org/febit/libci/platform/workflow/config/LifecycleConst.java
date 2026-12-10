/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.config;

import lombok.experimental.UtilityClass;

@UtilityClass
public class LifecycleConst {

    @UtilityClass
    public static class RoutingKeys {
        public static final String DELAYED_JOB = "lifecycle.delayed.job";
    }
}
