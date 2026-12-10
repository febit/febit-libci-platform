/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.audit;

import org.febit.lang.IEnumNameValued;

import org.febit.libci.platform.common.domain.operation.OperationAction;
import org.febit.libci.platform.common.domain.operation.OperationOutcome;
import org.febit.libci.platform.common.domain.operation.OperationSeverity;
import org.febit.libci.platform.common.domain.operation.OperationType;

import lombok.experimental.Accessors;

@lombok.Getter
@Accessors(fluent = true)
@lombok.RequiredArgsConstructor
public enum SysAuditType implements IEnumNameValued, OperationType {

    AUTH_LOGIN_SUCCEEDED(SysAuditObjectType.ACCOUNT, OperationAction.READ, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    AUTH_LOGIN_FAILED(SysAuditObjectType.ACCOUNT, OperationAction.READ, OperationOutcome.FAILURE,
            OperationSeverity.ELEVATED),
    AUTH_PASSWORD_CHANGED(SysAuditObjectType.ACCOUNT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    AUTH_TOKEN_RENEWED(SysAuditObjectType.ACCOUNT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    AUTH_MFA_ENABLED(SysAuditObjectType.ACCOUNT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    AUTH_MFA_DISABLED(SysAuditObjectType.ACCOUNT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),

    ACCOUNT_CREATED(SysAuditObjectType.ACCOUNT, OperationAction.CREATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    ACCOUNT_UPDATED(SysAuditObjectType.ACCOUNT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    ACCOUNT_ENABLED(SysAuditObjectType.ACCOUNT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    ACCOUNT_DISABLED(SysAuditObjectType.ACCOUNT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.CRITICAL),
    ACCOUNT_PASSWORD_RESET(SysAuditObjectType.ACCOUNT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    ACCOUNT_MFA_RESET(SysAuditObjectType.ACCOUNT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    ACCOUNT_DELETED(SysAuditObjectType.ACCOUNT, OperationAction.DELETE, OperationOutcome.SUCCESS,
            OperationSeverity.CRITICAL),

    PERMISSION_GRANTED(SysAuditObjectType.ACCOUNT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.CRITICAL),
    PERMISSION_REVOKED(SysAuditObjectType.ACCOUNT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.CRITICAL),
    PERMISSION_SET(SysAuditObjectType.ACCOUNT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.CRITICAL),

    BOT_TOKEN_ISSUED(SysAuditObjectType.ACCOUNT, OperationAction.EXECUTE, OperationOutcome.SUCCESS,
            OperationSeverity.CRITICAL),

    SPACE_CREATED(SysAuditObjectType.SPACE, OperationAction.CREATE, OperationOutcome.SUCCESS, OperationSeverity.NORMAL),
    SPACE_UPDATED(SysAuditObjectType.SPACE, OperationAction.UPDATE, OperationOutcome.SUCCESS, OperationSeverity.NORMAL),
    SPACE_MOVED(SysAuditObjectType.SPACE, OperationAction.UPDATE, OperationOutcome.SUCCESS, OperationSeverity.ELEVATED),
    SPACE_PATH_CHANGED(SysAuditObjectType.SPACE, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    SPACE_VISIBILITY_CHANGED(SysAuditObjectType.SPACE, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    SPACE_DELETED(SysAuditObjectType.SPACE, OperationAction.DELETE, OperationOutcome.SUCCESS,
            OperationSeverity.CRITICAL),

    MEMBER_ADDED(SysAuditObjectType.MEMBER, OperationAction.CREATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    MEMBER_REMOVED(SysAuditObjectType.MEMBER, OperationAction.DELETE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    MEMBER_ROLE_CHANGED(SysAuditObjectType.MEMBER, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),

    GIT_INSTANCE_CREATED(SysAuditObjectType.GIT_INSTANCE, OperationAction.CREATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    GIT_INSTANCE_UPDATED(SysAuditObjectType.GIT_INSTANCE, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    GIT_INSTANCE_ENABLED(SysAuditObjectType.GIT_INSTANCE, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    GIT_INSTANCE_DISABLED(SysAuditObjectType.GIT_INSTANCE, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.CRITICAL),

    SYSTEM_VARIABLE_CREATED(SysAuditObjectType.SYSTEM_VARIABLE, OperationAction.CREATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    SYSTEM_VARIABLE_UPDATED(SysAuditObjectType.SYSTEM_VARIABLE, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    SYSTEM_VARIABLE_DELETED(SysAuditObjectType.SYSTEM_VARIABLE, OperationAction.DELETE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),

    SYSTEM_RUNNER_CREATED(SysAuditObjectType.RUNNER, OperationAction.CREATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    SYSTEM_RUNNER_UPDATED(SysAuditObjectType.RUNNER, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    SYSTEM_RUNNER_STATUS_CHANGED(SysAuditObjectType.RUNNER, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    SYSTEM_RUNNER_DELETED(SysAuditObjectType.RUNNER, OperationAction.DELETE, OperationOutcome.SUCCESS,
            OperationSeverity.CRITICAL),
    SYSTEM_RUNNER_TOKEN_RENEWED(SysAuditObjectType.RUNNER, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),

    PROJECT_ARCHIVED(SysAuditObjectType.PROJECT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    PROJECT_UNARCHIVED(SysAuditObjectType.PROJECT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    PROJECT_UPDATED(SysAuditObjectType.PROJECT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    PROJECT_VISIBILITY_CHANGED(SysAuditObjectType.PROJECT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    PROJECT_PATH_CHANGED(SysAuditObjectType.PROJECT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    PROJECT_AVATAR_CHANGED(SysAuditObjectType.PROJECT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    PROJECT_DELETED(SysAuditObjectType.PROJECT, OperationAction.DELETE, OperationOutcome.SUCCESS,
            OperationSeverity.CRITICAL),

    PIPELINE_ADVANCED(SysAuditObjectType.PIPELINE, OperationAction.EXECUTE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    PIPELINE_CANCELED(SysAuditObjectType.PIPELINE, OperationAction.EXECUTE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    PIPELINE_CANCEL_ORPHANED(SysAuditObjectType.PIPELINE, OperationAction.EXECUTE, OperationOutcome.SUCCESS,
            OperationSeverity.CRITICAL),
    PIPELINE_RERUN(SysAuditObjectType.PIPELINE, OperationAction.EXECUTE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    JOB_CANCELED(SysAuditObjectType.JOB, OperationAction.EXECUTE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    JOB_RETRIED(SysAuditObjectType.JOB, OperationAction.EXECUTE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    HOLDOUT_PIPELINE_SYNCED(SysAuditObjectType.PIPELINE, OperationAction.EXECUTE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    HOLDOUT_PIPELINE_DELETED(SysAuditObjectType.PIPELINE, OperationAction.DELETE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    ;

    private final SysAuditObjectType objectType;
    private final OperationAction action;
    private final OperationOutcome outcome;
    private final OperationSeverity severity;
}
