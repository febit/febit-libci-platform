/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.model;

/**
 * Numeric resource ids are normalized to {@code long}, so Integer/Long boxing never causes an {@code equals} mismatch.
 */
public record SubscriptionKey(SubscriptionType type, Object resourceId) {

    public SubscriptionKey {
        if (resourceId instanceof Number number) {
            resourceId = number.longValue();
        }
    }
}
