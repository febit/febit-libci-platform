/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model;

import org.febit.boot.util.IErrors;

/**
 * Codes must keep the {@code RECONCILE_} prefix: the flat code space is shared across modules.
 */
@lombok.Getter
@lombok.RequiredArgsConstructor
public enum ReconcileErrors implements IErrors {

    RECONCILE_DB_STATE_NOT_FOUND(404),
    RECONCILE_ETCD_STATE_NOT_FOUND(404),
    RECONCILE_HOLDOUT_STATE_NOT_FOUND(404),
    ;

    private final int status;
    private final Logger logger;

    ReconcileErrors(int status) {
        this(status, Logger.DEBUG);
    }
}
