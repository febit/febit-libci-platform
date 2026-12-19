/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model;

import org.febit.boot.util.IErrors;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum WorkflowErrors implements IErrors {

    WORKFLOW_PLAN_INPUTS_VAR_REQUIRED(400, Logger.INFO),

    WORKFLOW_PLAN_CONFLICT(409, Logger.INFO),

    WORKFLOW_PLAN_EMPTY(422, Logger.INFO),
    WORKFLOW_PIPELINE_INVALID_REF(422, Logger.INFO),
    WORKFLOW_PROFILE_INVALID(422, Logger.INFO),
    ;

    private final int status;
    private final Logger logger;
}
