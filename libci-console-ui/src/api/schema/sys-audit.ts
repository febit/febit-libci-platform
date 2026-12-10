/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ActorType, OperationAction, OperationOutcome, OperationSeverity } from "./project";

export interface SysAuditPageQuery {
  size?: number;
}

export interface SysAuditAdminVO {
  id: string;
  type: SysAuditType;
  action: OperationAction;
  outcome: OperationOutcome;
  severity: OperationSeverity;
  actorType: ActorType;
  actorRef?: string | null;
  actorName?: string | null;
  objectType: SysAuditObjectType;
  objectId?: string | null;
  objectLabel?: string | null;
  sourceIp?: string | null;
  createdAt: string;
  data: Record<string, unknown>;
}

export interface SysAuditFilter {
  beforeId?: string;
  afterId?: string;
  types?: SysAuditType[];
  actorTypes?: ActorType[];
  severities?: OperationSeverity[];
  objectTypes?: SysAuditObjectType[];
  actions?: OperationAction[];
  outcomes?: OperationOutcome[];
  objectId?: string;
  from?: string;
  to?: string;
}

export type SysAuditType =
  | "AUTH_LOGIN_SUCCEEDED"
  | "AUTH_LOGIN_FAILED"
  | "AUTH_PASSWORD_CHANGED"
  | "AUTH_TOKEN_RENEWED"
  | "AUTH_MFA_ENABLED"
  | "AUTH_MFA_DISABLED"
  | "ACCOUNT_CREATED"
  | "ACCOUNT_UPDATED"
  | "ACCOUNT_ENABLED"
  | "ACCOUNT_DISABLED"
  | "ACCOUNT_PASSWORD_RESET"
  | "ACCOUNT_MFA_RESET"
  | "ACCOUNT_DELETED"
  | "PERMISSION_GRANTED"
  | "PERMISSION_REVOKED"
  | "PERMISSION_SET"
  | "BOT_TOKEN_ISSUED"
  | "SPACE_CREATED"
  | "SPACE_UPDATED"
  | "SPACE_MOVED"
  | "SPACE_PATH_CHANGED"
  | "SPACE_VISIBILITY_CHANGED"
  | "SPACE_DELETED"
  | "MEMBER_ADDED"
  | "MEMBER_REMOVED"
  | "MEMBER_ROLE_CHANGED"
  | "GIT_INSTANCE_CREATED"
  | "GIT_INSTANCE_UPDATED"
  | "GIT_INSTANCE_ENABLED"
  | "GIT_INSTANCE_DISABLED"
  | "SYSTEM_VARIABLE_CREATED"
  | "SYSTEM_VARIABLE_UPDATED"
  | "SYSTEM_VARIABLE_DELETED"
  | "SYSTEM_RUNNER_CREATED"
  | "SYSTEM_RUNNER_UPDATED"
  | "SYSTEM_RUNNER_STATUS_CHANGED"
  | "SYSTEM_RUNNER_DELETED"
  | "SYSTEM_RUNNER_TOKEN_RENEWED"
  | "PROJECT_ARCHIVED"
  | "PROJECT_UNARCHIVED"
  | "PROJECT_UPDATED"
  | "PROJECT_VISIBILITY_CHANGED"
  | "PROJECT_PATH_CHANGED"
  | "PROJECT_AVATAR_CHANGED"
  | "PROJECT_DELETED"
  | "PIPELINE_ADVANCED"
  | "PIPELINE_CANCELED"
  | "PIPELINE_CANCEL_ORPHANED"
  | "PIPELINE_RERUN"
  | "JOB_CANCELED"
  | "JOB_RETRIED"
  | "HOLDOUT_PIPELINE_SYNCED"
  | "HOLDOUT_PIPELINE_DELETED";

export type SysAuditObjectType =
  | "ACCOUNT"
  | "SPACE"
  | "MEMBER"
  | "PROJECT"
  | "GIT_INSTANCE"
  | "SYSTEM_VARIABLE"
  | "RUNNER"
  | "PIPELINE"
  | "JOB";

export type LoginFailureReason =
  | "NOT_FOUND"
  | "PASSWORD_NOT_SET"
  | "BAD_PASSWORD"
  | "BOT_LOGIN_FORBIDDEN"
  | "MFA_INVALID";
