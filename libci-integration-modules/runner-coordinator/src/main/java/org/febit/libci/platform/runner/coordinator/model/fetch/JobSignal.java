/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.fetch;

import org.jspecify.annotations.Nullable;


/**
 * Coarse coordinates only: waking is over-approximate, exact eligibility is decided by the query and CAS.
 */
public record JobSignal(
        @Nullable Long projectId,
        @Nullable Long gitRepoId,
        boolean sharedEnabled
) {
}
