/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model;

import org.febit.boot.util.IErrors;
import org.febit.lang.protocol.IResponse;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum LifecycleErrors implements IErrors {

    LIFECYCLE_PIPELINE_NOT_FOUND(404),
    LIFECYCLE_STAGE_NOT_FOUND(404, Logger.WARN),
    LIFECYCLE_JOB_NOT_FOUND(404, Logger.WARN),

    LIFECYCLE_JOB_SELECTION_REQUIRED(400),

    LIFECYCLE_PIPELINE_STATE_CONFLICT(409, Logger.INFO),
    LIFECYCLE_STAGE_STATE_CONFLICT(409, Logger.INFO),
    LIFECYCLE_STAGE_NOT_READY(409, Logger.INFO),
    LIFECYCLE_PIPELINE_DISALLOWED_BY_GRACE_PERIOD(409, Logger.INFO),
    LIFECYCLE_JOB_STATE_CONFLICT(409, Logger.INFO),
    LIFECYCLE_PIPELINE_CAS_FAILED(409, Logger.INFO),
    LIFECYCLE_STAGE_CAS_FAILED(409, Logger.INFO),
    LIFECYCLE_JOB_CAS_FAILED(409, Logger.INFO),

    LIFECYCLE_PIPELINE_ALREADY_INITIALIZED(422, Logger.INFO),
    LIFECYCLE_PIPELINE_DISALLOWED_BY_STATE(422, Logger.INFO),
    LIFECYCLE_JOB_DISALLOWED_BY_STATE(422, Logger.INFO),
    LIFECYCLE_PIPELINE_DISALLOWED_BY_RUNTIME_STATE(422, Logger.INFO),

    LIFECYCLE_PIPELINE_RUNTIME_UNREADABLE(503, Logger.WARN),
    LIFECYCLE_JOB_SCAN_FAILED(503, Logger.WARN),

    LIFECYCLE_JOB_CANCEL_INTERNAL_ERROR(500, Logger.WARN),
    LIFECYCLE_JOB_PLAN_INCONSISTENT(500, Logger.WARN),
    ;

    private final int status;
    private final Logger logger;

    LifecycleErrors(int status) {
        this(status, Logger.DEBUG);
    }

    public <T> IResponse<T> casFailed(Object target) {
        return response("Concurrent modification detected: {0}", target);
    }
}
