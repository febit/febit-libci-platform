/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import org.slf4j.MDC;

import lombok.experimental.UtilityClass;

import java.util.Map;
import java.util.function.Consumer;

/**
 * Captures MDC at wrap time; when a context is captured, each run restores the executing thread's previous context on exit.
 */
@UtilityClass
public class MdcScope {

    public static Runnable wrap(Runnable task) {
        var context = MDC.getCopyOfContextMap();
        if (context == null || context.isEmpty()) {
            return task;
        }
        return () -> runWith(context, task);
    }

    public static <T> Consumer<T> wrap(Consumer<T> action) {
        var context = MDC.getCopyOfContextMap();
        if (context == null || context.isEmpty()) {
            return action;
        }
        return value -> runWith(context, () -> action.accept(value));
    }

    private static void runWith(Map<String, String> context, Runnable task) {
        var previous = MDC.getCopyOfContextMap();
        MDC.setContextMap(context);
        try {
            task.run();
        } finally {
            if (previous == null) {
                MDC.clear();
            } else {
                MDC.setContextMap(previous);
            }
        }
    }
}
