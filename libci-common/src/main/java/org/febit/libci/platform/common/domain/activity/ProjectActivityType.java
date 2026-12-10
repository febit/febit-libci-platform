/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.activity;

import org.febit.lang.IEnumNameValued;

import org.febit.libci.platform.common.domain.operation.OperationAction;
import org.febit.libci.platform.common.domain.operation.OperationOutcome;
import org.febit.libci.platform.common.domain.operation.OperationSeverity;
import org.febit.libci.platform.common.domain.operation.OperationType;

import lombok.experimental.Accessors;

@lombok.Getter
@Accessors(fluent = true)
@lombok.RequiredArgsConstructor
public enum ProjectActivityType implements IEnumNameValued, OperationType {

    PROJECT_CREATED(ProjectActivityObjectType.PROJECT, OperationAction.CREATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    PROJECT_UPDATED(ProjectActivityObjectType.PROJECT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    PROJECT_PATH_CHANGED(ProjectActivityObjectType.PROJECT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    PROJECT_ARCHIVED(ProjectActivityObjectType.PROJECT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    PROJECT_UNARCHIVED(ProjectActivityObjectType.PROJECT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    PROJECT_VISIBILITY_CHANGED(ProjectActivityObjectType.PROJECT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    PROJECT_AVATAR_CHANGED(ProjectActivityObjectType.PROJECT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    PROJECT_DELETED(ProjectActivityObjectType.PROJECT, OperationAction.DELETE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),

    PIPELINE_TRIGGERED(ProjectActivityObjectType.PIPELINE, OperationAction.EXECUTE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    PIPELINE_SUCCEEDED(ProjectActivityObjectType.PIPELINE, OperationAction.EXECUTE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    PIPELINE_FAILED(ProjectActivityObjectType.PIPELINE, OperationAction.EXECUTE, OperationOutcome.FAILURE,
            OperationSeverity.CRITICAL),
    PIPELINE_CANCELED(ProjectActivityObjectType.PIPELINE, OperationAction.EXECUTE, OperationOutcome.FAILURE,
            OperationSeverity.ELEVATED),

    JOB_MANUAL_CONFIRMED(ProjectActivityObjectType.JOB, OperationAction.EXECUTE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    JOB_MANUAL_REJECTED(ProjectActivityObjectType.JOB, OperationAction.EXECUTE, OperationOutcome.FAILURE,
            OperationSeverity.ELEVATED),
    JOB_RETRIED(ProjectActivityObjectType.JOB, OperationAction.EXECUTE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    JOB_CANCELED(ProjectActivityObjectType.JOB, OperationAction.EXECUTE, OperationOutcome.FAILURE,
            OperationSeverity.ELEVATED),

    MEMBER_ADDED(ProjectActivityObjectType.MEMBER, OperationAction.CREATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    MEMBER_REMOVED(ProjectActivityObjectType.MEMBER, OperationAction.DELETE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    MEMBER_ROLE_CHANGED(ProjectActivityObjectType.MEMBER, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),

    VARIABLE_CREATED(ProjectActivityObjectType.VARIABLE, OperationAction.CREATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    VARIABLE_UPDATED(ProjectActivityObjectType.VARIABLE, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    VARIABLE_DELETED(ProjectActivityObjectType.VARIABLE, OperationAction.DELETE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),

    SETTING_CHANGED(ProjectActivityObjectType.GIT_REPO, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),

    GIT_REPO_LINKED(ProjectActivityObjectType.GIT_REPO, OperationAction.CREATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    GIT_REPO_UNLINKED(ProjectActivityObjectType.GIT_REPO, OperationAction.DELETE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    GIT_REPO_ARCHIVED(ProjectActivityObjectType.GIT_REPO, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    GIT_REPO_UNARCHIVED(ProjectActivityObjectType.GIT_REPO, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),

    RUNNER_BOUND(ProjectActivityObjectType.RUNNER, OperationAction.CREATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    RUNNER_UNBOUND(ProjectActivityObjectType.RUNNER, OperationAction.DELETE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),

    GIT_WEBHOOK_CREATED(ProjectActivityObjectType.WEBHOOK, OperationAction.CREATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    GIT_WEBHOOK_UPDATED(ProjectActivityObjectType.WEBHOOK, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    GIT_WEBHOOK_DELETED(ProjectActivityObjectType.WEBHOOK, OperationAction.DELETE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    ;

    private final ProjectActivityObjectType objectType;
    private final OperationAction action;
    private final OperationOutcome outcome;
    private final OperationSeverity severity;
}
