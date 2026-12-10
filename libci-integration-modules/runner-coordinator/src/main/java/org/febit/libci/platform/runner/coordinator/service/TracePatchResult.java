/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

public sealed interface TracePatchResult {

    record Appended(long nextOffset) implements TracePatchResult {
    }

    record RangeMismatch(long storedSize, long requestedStart) implements TracePatchResult {
    }
}
