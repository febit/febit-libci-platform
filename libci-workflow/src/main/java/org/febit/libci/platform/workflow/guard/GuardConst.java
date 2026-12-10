/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.guard;

import lombok.experimental.UtilityClass;

@UtilityClass
public class GuardConst {

    @UtilityClass
    public static class RoutingKeys {

        public static final String STUCK_PIPELINE = "guard.stuck.pipeline";
        public static final String STUCK_RUNNER = "guard.stuck.runner";

        public static final String STUCK_JOB = "guard.stuck.job";
        public static final String STUCK_DELAYED_JOB = "guard.stuck.delayed.job";

        public static final String CLEANUP = "guard.cleanup";
        public static final String ORPHAN = "guard.orphan";
    }
}
