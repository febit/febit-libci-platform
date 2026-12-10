/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.jspecify.annotations.Nullable;

/**
 * @param lastAttemptAtMs epoch millis of the last cleanup attempt
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CleanupState(
        @lombok.With int reconcileFailures,
        @lombok.With int deleteFailures,
        @lombok.With int holdoutFallback,
        @lombok.With @Nullable String lastError,
        @lombok.With long lastAttemptAtMs
) {

    public static final int RECONCILE_FAILURE_THRESHOLD = 5;
    public static final int DELETE_FAILURE_THRESHOLD = 3;

    public static CleanupState init() {
        return new CleanupState(0, 0, 0, null, 0L);
    }

    public CleanupState withReconcileFailure(String error) {
        return this.withReconcileFailures(reconcileFailures + 1)
                .withLastError(error)
                .withLastAttemptAtMs(System.currentTimeMillis());
    }

    public CleanupState withDeleteFailure(String error) {
        return this.withDeleteFailures(deleteFailures + 1)
                .withLastError(error)
                .withLastAttemptAtMs(System.currentTimeMillis());
    }

    public CleanupState markHoldoutFallback() {
        return this.withHoldoutFallback(holdoutFallback + 1)
                .withLastAttemptAtMs(System.currentTimeMillis());
    }

    public boolean isInHoldoutFallback() {
        return holdoutFallback > 0;
    }

    public boolean isReconcileThresholdMet() {
        return reconcileFailures >= RECONCILE_FAILURE_THRESHOLD;
    }

    public boolean isDeleteThresholdMet() {
        return deleteFailures >= DELETE_FAILURE_THRESHOLD;
    }
}
