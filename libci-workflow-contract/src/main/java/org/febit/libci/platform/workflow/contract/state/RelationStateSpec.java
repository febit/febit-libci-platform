/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

public interface RelationStateSpec {

    @Nullable
    JobAttemptStatus depStatus();

    @Nullable
    Instant determinedAt();

    @Nullable
    Instant updatedAt();
}
