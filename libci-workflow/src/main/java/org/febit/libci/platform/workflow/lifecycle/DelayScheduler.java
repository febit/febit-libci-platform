/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;

import java.time.Instant;

@FunctionalInterface
public interface DelayScheduler {

    void delay(JobAttemptStub attempt, Instant until);
}
