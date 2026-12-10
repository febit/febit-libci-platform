/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Component } from "vue";
import type {
  AccountKind,
  AccountStatus,
  ActorType,
  CiVariableKind,
  CiVarNamespaceFlag,
  GitEventDecision,
  GitInstanceKind,
  IssuedCredentialScope,
  IssuedCredentialSubjectType,
  JobAttemptStatus,
  LoginFailureReason,
  OperationAction,
  OperationOutcome,
  OperationSeverity,
  PipelineStatus,
  ProjectActivityObjectType,
  ProjectActivityType,
  ProjectRole,
  ProjectSpaceRole,
  ProtectedRef,
  RefInputKind,
  RunnerAccessLevel,
  SshKeyAlgorithm,
  StageStatus,
  SysAuditObjectType,
  SysAuditType,
  SystemInfoSensitivity,
  Tier,
  Visibility,
} from "@/api/schema";
import type { JobArtifactType } from "@/api/schema/job";
import {
  IconLucideCheck,
  IconLucideCircle,
  IconLucideCircleSlash,
  IconLucideClock,
  IconLucideGitBranch,
  IconLucideGitCommit,
  IconLucideLoader,
  IconLucideTag,
  IconLucideX,
  IconSimpleIconsGit,
  IconSimpleIconsGitea,
  IconSimpleIconsGithub,
  IconSimpleIconsGitlab,
} from "@/shared/components/enum/icons";
import i18n from "@/shared/i18n";
import { STATUS_COLORS } from "@/shared/utils/statusColors";
import { autoTagBaseColor } from "@/shared/utils/tagColors";
import type { BooleanKey, EnumItem, EnumItemWithIcon } from "@/domain/enums";
import { enumLabel } from "@/domain/enums";

// A missing entry falls back to the raw enum value: showing `enum.pipelineStatus.failed` leaks the key, and the key
// audit only inspects static literals, so it cannot catch this path.
const L = (ns: string, key: string) => () => {
  const path = `enum.${ns}.${key}`;
  return i18n.global.te(path) ? i18n.global.t(path) : key;
};

const VISIBILITY = {
  PRIVATE: { label: L("visibility", "PRIVATE"), theme: "error", color: STATUS_COLORS.danger },
  INTERNAL: { label: L("visibility", "INTERNAL"), theme: "warning", color: STATUS_COLORS.warning },
  PUBLIC: { label: L("visibility", "PUBLIC"), theme: "success", color: STATUS_COLORS.success },
} as const satisfies Record<Visibility, EnumItem>;

const PROJECT_ROLE = {
  VIEWER: { label: L("projectRole", "VIEWER"), theme: "default", color: STATUS_COLORS.neutral },
  DEVELOPER: { label: L("projectRole", "DEVELOPER"), theme: "info", color: STATUS_COLORS.info },
  MAINTAINER: { label: L("projectRole", "MAINTAINER"), theme: "info", color: "#8b5cf6" },
  OWNER: { label: L("projectRole", "OWNER"), theme: "primary", color: "#2f6af0" },
} as const satisfies Record<ProjectRole, EnumItem>;

const PROJECT_SPACE_ROLE = {
  OWNER: { label: L("projectSpaceRole", "OWNER"), theme: "primary", color: "#2f6af0" },
  MAINTAINER: { label: L("projectSpaceRole", "MAINTAINER"), theme: "info", color: "#8b5cf6" },
  USER: { label: L("projectSpaceRole", "USER"), theme: "default", color: STATUS_COLORS.neutral },
} as const satisfies Record<ProjectSpaceRole, EnumItem>;

const RUNNER_ACCESS_LEVEL = {
  not_protected: { label: L("runnerAccessLevel", "not_protected"), theme: "warning", color: STATUS_COLORS.warning },
  ref_protected: { label: L("runnerAccessLevel", "ref_protected"), theme: "success", color: STATUS_COLORS.success },
} as const satisfies Record<RunnerAccessLevel, EnumItem>;

const GIT_INSTANCE_KIND = {
  GITEA_CE: {
    label: L("gitInstanceKind", "GITEA_CE"),
    color: "#609926",
    icon: IconSimpleIconsGitea,
    iconColor: "#609926",
  },
  GITEA_CLOUD: {
    label: L("gitInstanceKind", "GITEA_CLOUD"),
    color: "#609926",
    icon: IconSimpleIconsGitea,
    iconColor: "#609926",
  },
  GITEA_ENTERPRISE: {
    label: L("gitInstanceKind", "GITEA_ENTERPRISE"),
    color: "#609926",
    icon: IconSimpleIconsGitea,
    iconColor: "#609926",
  },
  GITHUB: {
    label: L("gitInstanceKind", "GITHUB"),
    color: "#181717",
    icon: IconSimpleIconsGithub,
    iconColor: "#181717",
  },
  GITLAB_CE: {
    label: L("gitInstanceKind", "GITLAB_CE"),
    color: "#FC6D26",
    icon: IconSimpleIconsGitlab,
    iconColor: "#FC6D26",
  },
  GITLAB_PREMIUM: {
    label: L("gitInstanceKind", "GITLAB_PREMIUM"),
    color: "#FC6D26",
    icon: IconSimpleIconsGitlab,
    iconColor: "#FC6D26",
  },
  GITLAB_ULTIMATE: {
    label: L("gitInstanceKind", "GITLAB_ULTIMATE"),
    color: "#FC6D26",
    icon: IconSimpleIconsGitlab,
    iconColor: "#FC6D26",
  },
  OTHERS: {
    label: L("gitInstanceKind", "OTHERS"),
    color: "#F34F29",
    icon: IconSimpleIconsGit,
    iconColor: "#F34F29",
  },
} as const satisfies Record<GitInstanceKind, EnumItemWithIcon>;

export function gitInstanceKindMeta(kind?: GitInstanceKind | null): EnumItemWithIcon {
  return (GIT_INSTANCE_KIND as Record<string, EnumItemWithIcon>)[kind ?? "OTHERS"] ?? GIT_INSTANCE_KIND.OTHERS;
}

const CI_VARIABLE_KIND = {
  ENV: { label: L("ciVariableKind", "ENV"), theme: "info", color: "#0891b2" },
  FILE: { label: L("ciVariableKind", "FILE"), theme: "info", color: "#818cf8" },
} as const satisfies Record<CiVariableKind, EnumItem>;

const TIER = {
  production: { label: L("tier", "production"), theme: "primary", color: "#2f6af0" },
  staging: { label: L("tier", "staging"), theme: "info", color: "#0891b2" },
  testing: { label: L("tier", "testing"), theme: "info", color: "#8b5cf6" },
  development: { label: L("tier", "development"), theme: "success", color: STATUS_COLORS.success },
  other: { label: L("tier", "other"), theme: "default", color: STATUS_COLORS.neutral },
} as const satisfies Record<Tier, EnumItem>;

const ACCOUNT_KIND = {
  USER: { label: L("accountKind", "USER"), theme: "info", color: STATUS_COLORS.info },
  BOT: { label: L("accountKind", "BOT"), theme: "info", color: "#8b5cf6" },
} as const satisfies Record<AccountKind, EnumItem>;

const PIPELINE_STATUS = {
  created: { label: L("pipelineStatus", "created"), theme: "default", color: STATUS_COLORS.queued },
  running: { label: L("pipelineStatus", "running"), theme: "info", color: STATUS_COLORS.info },
  retry_resetting: { label: L("pipelineStatus", "retry_resetting"), theme: "warning", color: STATUS_COLORS.manual },
  canceling: { label: L("pipelineStatus", "canceling"), theme: "warning", color: STATUS_COLORS.canceling },
  success: { label: L("pipelineStatus", "success"), theme: "success", color: STATUS_COLORS.success },
  failed: { label: L("pipelineStatus", "failed"), theme: "error", color: STATUS_COLORS.danger },
  canceled: { label: L("pipelineStatus", "canceled"), theme: "warning", color: STATUS_COLORS.canceled },
} as const satisfies Record<PipelineStatus, EnumItem>;

const STAGE_STATUS = {
  waiting: { label: L("stageStatus", "waiting"), theme: "default", color: STATUS_COLORS.queued },
  running: { label: L("stageStatus", "running"), theme: "info", color: STATUS_COLORS.info },
  canceling: { label: L("stageStatus", "canceling"), theme: "warning", color: STATUS_COLORS.canceling },
  skipped: { label: L("stageStatus", "skipped"), theme: "default", color: STATUS_COLORS.neutral },
  canceled: { label: L("stageStatus", "canceled"), theme: "warning", color: STATUS_COLORS.canceled },
  failed: { label: L("stageStatus", "failed"), theme: "error", color: STATUS_COLORS.danger },
  success: { label: L("stageStatus", "success"), theme: "success", color: STATUS_COLORS.success },
} as const satisfies Record<StageStatus, EnumItem>;

const SYSTEM_INFO_SENSITIVITY = {
  PUBLIC: { label: L("systemInfoSensitivity", "PUBLIC"), theme: "default", color: STATUS_COLORS.neutral },
  INTERNAL: { label: L("systemInfoSensitivity", "INTERNAL"), theme: "info", color: STATUS_COLORS.info },
  RESTRICTED: { label: L("systemInfoSensitivity", "RESTRICTED"), theme: "error", color: STATUS_COLORS.danger },
} as const satisfies Record<SystemInfoSensitivity, EnumItem>;

const JOB_ATTEMPT_STATUS = {
  created: { label: L("jobAttemptStatus", "created"), theme: "default", color: STATUS_COLORS.queued },
  manual: { label: L("jobAttemptStatus", "manual"), theme: "warning", color: STATUS_COLORS.manual },
  pending: { label: L("jobAttemptStatus", "pending"), theme: "default", color: STATUS_COLORS.queued },
  preparing: { label: L("jobAttemptStatus", "preparing"), theme: "info", color: STATUS_COLORS.info },
  scheduled: { label: L("jobAttemptStatus", "scheduled"), theme: "info", color: STATUS_COLORS.info },
  delayed: { label: L("jobAttemptStatus", "delayed"), theme: "default", color: STATUS_COLORS.queued },
  running: { label: L("jobAttemptStatus", "running"), theme: "info", color: STATUS_COLORS.info },
  canceling: { label: L("jobAttemptStatus", "canceling"), theme: "warning", color: STATUS_COLORS.canceling },
  skipped: { label: L("jobAttemptStatus", "skipped"), theme: "default", color: STATUS_COLORS.neutral },
  canceled: { label: L("jobAttemptStatus", "canceled"), theme: "warning", color: STATUS_COLORS.canceled },
  failed: { label: L("jobAttemptStatus", "failed"), theme: "error", color: STATUS_COLORS.danger },
  success: { label: L("jobAttemptStatus", "success"), theme: "success", color: STATUS_COLORS.success },
} as const satisfies Record<JobAttemptStatus, EnumItem>;

const NAMESPACE_FLAG = {
  protected: { label: L("namespaceFlag", "protected"), theme: "warning", color: STATUS_COLORS.warning },
  requireApproval: { label: L("namespaceFlag", "requireApproval"), theme: "default", color: STATUS_COLORS.neutral },
} as const satisfies Record<CiVarNamespaceFlag, EnumItem>;

/** Contract: must match backend protected-ref match-type semantics. */
const PROTECTED_REF_MATCH_TYPE = {
  EXACT: { label: L("protectedRefMatchType", "EXACT"), theme: "default", color: STATUS_COLORS.neutral },
  PREFIX: { label: L("protectedRefMatchType", "PREFIX"), theme: "default", color: STATUS_COLORS.neutral },
  ANT: { label: L("protectedRefMatchType", "ANT"), theme: "default", color: STATUS_COLORS.neutral },
  REGEX: { label: L("protectedRefMatchType", "REGEX"), theme: "default", color: STATUS_COLORS.neutral },
} as const satisfies Record<ProtectedRef["matchType"], EnumItem>;

const ONLINE = {
  T: { label: L("online", "T"), theme: "success", color: STATUS_COLORS.success, value: true },
  F: { label: L("online", "F"), theme: "warning", color: STATUS_COLORS.warning, value: false },
} as const satisfies Record<BooleanKey, EnumItem>;

const LOCKED = {
  T: { label: L("locked", "T"), theme: "error", color: STATUS_COLORS.danger, value: true },
  F: { label: L("locked", "F"), theme: "default", color: STATUS_COLORS.neutral, value: false },
} as const satisfies Record<BooleanKey, EnumItem>;

const RUNNER_MAINTENANCE = {
  ENABLED: { label: L("runnerMaintenance", "ENABLED"), theme: "success", color: STATUS_COLORS.success },
  DISABLED: { label: L("runnerMaintenance", "DISABLED"), theme: "warning", color: STATUS_COLORS.warning },
  LOCKED: { label: L("runnerMaintenance", "LOCKED"), theme: "error", color: STATUS_COLORS.danger },
  DEREGISTERED: { label: L("runnerMaintenance", "DEREGISTERED"), theme: "default", color: STATUS_COLORS.neutral },
} as const satisfies Record<string, EnumItem>;

const MASKED = {
  T: { label: L("masked", "T"), theme: "warning", color: STATUS_COLORS.warning, value: true },
  F: { label: L("masked", "F"), theme: "default", color: STATUS_COLORS.neutral, value: false },
} as const satisfies Record<BooleanKey, EnumItem>;

const ENABLED = {
  T: { label: L("enabled", "T"), theme: "success", color: STATUS_COLORS.success, value: true },
  F: { label: L("enabled", "F"), theme: "warning", color: STATUS_COLORS.warning, value: false },
} as const satisfies Record<BooleanKey, EnumItem>;

const ACCOUNT_STATUS = {
  ACTIVE: { label: L("accountStatus", "ACTIVE"), theme: "success", color: STATUS_COLORS.success },
  BLOCKED: { label: L("accountStatus", "BLOCKED"), theme: "warning", color: STATUS_COLORS.warning },
  DEACTIVATED: { label: L("accountStatus", "DEACTIVATED"), theme: "default", color: STATUS_COLORS.neutral },
} as const satisfies Record<AccountStatus, EnumItem>;

const MFA_ENABLED = {
  T: { label: L("mfaEnabled", "T"), theme: "success", color: STATUS_COLORS.success, value: true },
  F: { label: L("mfaEnabled", "F"), theme: "default", color: STATUS_COLORS.neutral, value: false },
} as const satisfies Record<BooleanKey, EnumItem>;

const ARCHIVED = {
  T: { label: L("archived", "T"), theme: "warning", color: STATUS_COLORS.warning, value: true },
  F: { label: L("archived", "F"), theme: "success", color: STATUS_COLORS.success, value: false },
} as const satisfies Record<BooleanKey, EnumItem>;

const DELETED = {
  T: { label: L("deleted", "T"), theme: "error", color: STATUS_COLORS.danger, value: true },
  F: { label: L("deleted", "F"), theme: "default", color: STATUS_COLORS.neutral, value: false },
} as const satisfies Record<BooleanKey, EnumItem>;

const GIT_REF_KIND = {
  BRANCH: {
    label: L("gitRefKind", "BRANCH"),
    theme: "info",
    color: STATUS_COLORS.info,
    icon: IconLucideGitBranch,
    iconColor: STATUS_COLORS.info,
  },
  TAG: {
    label: L("gitRefKind", "TAG"),
    theme: "warning",
    color: STATUS_COLORS.warning,
    icon: IconLucideTag,
    iconColor: STATUS_COLORS.warning,
  },
  COMMIT: {
    label: L("gitRefKind", "COMMIT"),
    theme: "success",
    color: STATUS_COLORS.success,
    icon: IconLucideGitCommit,
    iconColor: STATUS_COLORS.success,
  },
} as const satisfies Record<RefInputKind, EnumItemWithIcon>;

/** Shared by pipelines and job attempts: the two must never disagree on what counts as running. */
export const PIPELINE_STATUS_SPINNING: ReadonlySet<PipelineStatus | JobAttemptStatus> = new Set([
  "running",
  "preparing",
  "canceling",
  "retry_resetting",
]);

/** Partial on purpose: callers must handle a missing entry. */
export const PIPELINE_STATUS_ICON: Partial<Record<PipelineStatus | JobAttemptStatus, Component>> = {
  created: IconLucideCircle,
  manual: IconLucideClock,
  pending: IconLucideClock,
  preparing: IconLucideLoader,
  scheduled: IconLucideClock,
  running: IconLucideLoader,
  retry_resetting: IconLucideLoader,
  canceling: IconLucideLoader,
  success: IconLucideCheck,
  failed: IconLucideX,
  canceled: IconLucideCircleSlash,
};

export interface PipelineStatusMeta {
  icon: Component;
  spin: boolean;
}

/** Returns `null` for statuses without a visual; callers must fall back. */
export function pipelineStatusMeta(status: PipelineStatus | JobAttemptStatus): PipelineStatusMeta | null {
  const icon = PIPELINE_STATUS_ICON[status];
  return icon ? { icon, spin: PIPELINE_STATUS_SPINNING.has(status) } : null;
}

const ACTIVITY_TYPE: Record<ProjectActivityType, EnumItem> = {
  PROJECT_CREATED: { label: L("activityType", "PROJECT_CREATED"), theme: "success", color: STATUS_COLORS.success },
  PROJECT_UPDATED: { label: L("activityType", "PROJECT_UPDATED"), theme: "info", color: STATUS_COLORS.info },
  PROJECT_PATH_CHANGED: {
    label: L("activityType", "PROJECT_PATH_CHANGED"),
    theme: "warning",
    color: STATUS_COLORS.warning,
  },
  PROJECT_ARCHIVED: { label: L("activityType", "PROJECT_ARCHIVED"), theme: "primary" },
  PROJECT_UNARCHIVED: { label: L("activityType", "PROJECT_UNARCHIVED"), theme: "primary" },
  PROJECT_VISIBILITY_CHANGED: {
    label: L("activityType", "PROJECT_VISIBILITY_CHANGED"),
    theme: "info",
    color: STATUS_COLORS.info,
  },
  PROJECT_AVATAR_CHANGED: {
    label: L("activityType", "PROJECT_AVATAR_CHANGED"),
    theme: "info",
    color: STATUS_COLORS.info,
  },
  PROJECT_DELETED: { label: L("activityType", "PROJECT_DELETED"), theme: "error", color: STATUS_COLORS.danger },
  PIPELINE_TRIGGERED: { label: L("activityType", "PIPELINE_TRIGGERED"), theme: "info", color: STATUS_COLORS.info },
  PIPELINE_SUCCEEDED: {
    label: L("activityType", "PIPELINE_SUCCEEDED"),
    theme: "success",
    color: STATUS_COLORS.success,
  },
  PIPELINE_FAILED: { label: L("activityType", "PIPELINE_FAILED"), theme: "error", color: STATUS_COLORS.danger },
  PIPELINE_CANCELED: { label: L("activityType", "PIPELINE_CANCELED"), theme: "warning", color: STATUS_COLORS.warning },
  JOB_MANUAL_CONFIRMED: {
    label: L("activityType", "JOB_MANUAL_CONFIRMED"),
    theme: "success",
    color: STATUS_COLORS.success,
  },
  JOB_MANUAL_REJECTED: {
    label: L("activityType", "JOB_MANUAL_REJECTED"),
    theme: "warning",
    color: STATUS_COLORS.warning,
  },
  JOB_RETRIED: {
    label: L("activityType", "JOB_RETRIED"),
    theme: "info",
    color: STATUS_COLORS.info,
  },
  JOB_CANCELED: {
    label: L("activityType", "JOB_CANCELED"),
    theme: "warning",
    color: STATUS_COLORS.warning,
  },
  MEMBER_ADDED: { label: L("activityType", "MEMBER_ADDED"), theme: "success", color: STATUS_COLORS.success },
  MEMBER_REMOVED: { label: L("activityType", "MEMBER_REMOVED"), theme: "error", color: STATUS_COLORS.danger },
  MEMBER_ROLE_CHANGED: { label: L("activityType", "MEMBER_ROLE_CHANGED"), theme: "info", color: STATUS_COLORS.info },
  VARIABLE_CREATED: { label: L("activityType", "VARIABLE_CREATED"), theme: "success", color: STATUS_COLORS.success },
  VARIABLE_UPDATED: { label: L("activityType", "VARIABLE_UPDATED"), theme: "info", color: STATUS_COLORS.info },
  VARIABLE_DELETED: { label: L("activityType", "VARIABLE_DELETED"), theme: "error", color: STATUS_COLORS.danger },
  SETTING_CHANGED: { label: L("activityType", "SETTING_CHANGED"), theme: "info", color: STATUS_COLORS.info },
  GIT_REPO_LINKED: { label: L("activityType", "GIT_REPO_LINKED"), theme: "success", color: STATUS_COLORS.success },
  GIT_REPO_UNLINKED: { label: L("activityType", "GIT_REPO_UNLINKED"), theme: "warning", color: STATUS_COLORS.warning },
  GIT_REPO_ARCHIVED: { label: L("activityType", "GIT_REPO_ARCHIVED"), theme: "warning", color: STATUS_COLORS.warning },
  GIT_REPO_UNARCHIVED: { label: L("activityType", "GIT_REPO_UNARCHIVED"), theme: "info", color: STATUS_COLORS.info },
  RUNNER_BOUND: { label: L("activityType", "RUNNER_BOUND"), theme: "success", color: STATUS_COLORS.success },
  RUNNER_UNBOUND: { label: L("activityType", "RUNNER_UNBOUND"), theme: "warning", color: STATUS_COLORS.warning },
  GIT_WEBHOOK_CREATED: {
    label: L("activityType", "GIT_WEBHOOK_CREATED"),
    theme: "success",
    color: STATUS_COLORS.success,
  },
  GIT_WEBHOOK_UPDATED: { label: L("activityType", "GIT_WEBHOOK_UPDATED"), theme: "info", color: STATUS_COLORS.info },
  GIT_WEBHOOK_DELETED: { label: L("activityType", "GIT_WEBHOOK_DELETED"), theme: "error", color: STATUS_COLORS.danger },
} satisfies Record<ProjectActivityType, EnumItem>;

const OPERATION_ACTION: Record<OperationAction, EnumItem> = {
  CREATE: { label: L("operationAction", "CREATE"), theme: "success", color: STATUS_COLORS.success },
  READ: { label: L("operationAction", "READ"), theme: "default", color: STATUS_COLORS.neutral },
  UPDATE: { label: L("operationAction", "UPDATE"), theme: "info", color: STATUS_COLORS.info },
  DELETE: { label: L("operationAction", "DELETE"), theme: "error", color: STATUS_COLORS.danger },
  EXECUTE: { label: L("operationAction", "EXECUTE"), theme: "info", color: "#8b5cf6" },
} satisfies Record<OperationAction, EnumItem>;

const OPERATION_OUTCOME: Record<OperationOutcome, EnumItem> = {
  SUCCESS: { label: L("operationOutcome", "SUCCESS"), theme: "success", color: STATUS_COLORS.success },
  FAILURE: { label: L("operationOutcome", "FAILURE"), theme: "error", color: STATUS_COLORS.danger },
} satisfies Record<OperationOutcome, EnumItem>;

const OPERATION_SEVERITY: Record<OperationSeverity, EnumItem> = {
  NORMAL: { label: L("operationSeverity", "NORMAL"), theme: "default", color: STATUS_COLORS.neutral },
  ELEVATED: { label: L("operationSeverity", "ELEVATED"), theme: "warning", color: STATUS_COLORS.warning },
  CRITICAL: { label: L("operationSeverity", "CRITICAL"), theme: "error", color: STATUS_COLORS.danger },
} satisfies Record<OperationSeverity, EnumItem>;

const ACTIVITY_OBJECT_TYPE: Record<ProjectActivityObjectType, EnumItem> = {
  PROJECT: { label: L("activityObjectType", "PROJECT"), theme: "info", color: "#8b5cf6" },
  PIPELINE: { label: L("activityObjectType", "PIPELINE"), theme: "info", color: "#2563eb" },
  JOB: { label: L("activityObjectType", "JOB"), theme: "warning", color: "#8b5cf6" },
  MEMBER: { label: L("activityObjectType", "MEMBER"), theme: "warning", color: STATUS_COLORS.warning },
  VARIABLE: { label: L("activityObjectType", "VARIABLE"), theme: "warning", color: "#a855f7" },
  GIT_REPO: { label: L("activityObjectType", "GIT_REPO"), theme: "info", color: "#0891b2" },
  RUNNER: { label: L("activityObjectType", "RUNNER"), theme: "info", color: "#6366f1" },
  WEBHOOK: { label: L("activityObjectType", "WEBHOOK"), theme: "warning", color: "#db2777" },
} satisfies Record<ProjectActivityObjectType, EnumItem>;

const ACTOR_TYPE: Record<ActorType, EnumItem> = {
  USER: { label: L("actorType", "USER"), theme: "info", color: "#0891b2" },
  BOT: { label: L("actorType", "BOT"), theme: "info", color: "#7c3aed" },
  EXTERNAL: { label: L("actorType", "EXTERNAL"), theme: "default", color: STATUS_COLORS.neutral },
  SYSTEM: { label: L("actorType", "SYSTEM"), theme: "info", color: STATUS_COLORS.info },
  ANONYMOUS: { label: L("actorType", "ANONYMOUS"), theme: "default", color: STATUS_COLORS.neutral },
} satisfies Record<ActorType, EnumItem>;

const SYS_AUDIT_TYPE: Record<SysAuditType, EnumItem> = {
  AUTH_LOGIN_SUCCEEDED: {
    label: L("sysAuditType", "AUTH_LOGIN_SUCCEEDED"),
    theme: "success",
    color: STATUS_COLORS.success,
  },
  AUTH_LOGIN_FAILED: { label: L("sysAuditType", "AUTH_LOGIN_FAILED"), theme: "error", color: STATUS_COLORS.danger },
  AUTH_PASSWORD_CHANGED: {
    label: L("sysAuditType", "AUTH_PASSWORD_CHANGED"),
    theme: "warning",
    color: STATUS_COLORS.warning,
  },
  AUTH_TOKEN_RENEWED: { label: L("sysAuditType", "AUTH_TOKEN_RENEWED"), theme: "info", color: STATUS_COLORS.info },
  AUTH_MFA_ENABLED: { label: L("sysAuditType", "AUTH_MFA_ENABLED"), theme: "warning", color: STATUS_COLORS.warning },
  AUTH_MFA_DISABLED: { label: L("sysAuditType", "AUTH_MFA_DISABLED"), theme: "error", color: STATUS_COLORS.danger },
  ACCOUNT_CREATED: { label: L("sysAuditType", "ACCOUNT_CREATED"), theme: "success", color: STATUS_COLORS.success },
  ACCOUNT_UPDATED: { label: L("sysAuditType", "ACCOUNT_UPDATED"), theme: "info", color: STATUS_COLORS.info },
  ACCOUNT_ENABLED: { label: L("sysAuditType", "ACCOUNT_ENABLED"), theme: "success", color: STATUS_COLORS.success },
  ACCOUNT_DISABLED: { label: L("sysAuditType", "ACCOUNT_DISABLED"), theme: "error", color: STATUS_COLORS.danger },
  ACCOUNT_PASSWORD_RESET: {
    label: L("sysAuditType", "ACCOUNT_PASSWORD_RESET"),
    theme: "warning",
    color: STATUS_COLORS.warning,
  },
  ACCOUNT_MFA_RESET: {
    label: L("sysAuditType", "ACCOUNT_MFA_RESET"),
    theme: "warning",
    color: STATUS_COLORS.warning,
  },
  ACCOUNT_DELETED: { label: L("sysAuditType", "ACCOUNT_DELETED"), theme: "error", color: STATUS_COLORS.danger },
  PERMISSION_GRANTED: {
    label: L("sysAuditType", "PERMISSION_GRANTED"),
    theme: "warning",
    color: STATUS_COLORS.warning,
  },
  PERMISSION_REVOKED: { label: L("sysAuditType", "PERMISSION_REVOKED"), theme: "error", color: STATUS_COLORS.danger },
  PERMISSION_SET: { label: L("sysAuditType", "PERMISSION_SET"), theme: "info", color: STATUS_COLORS.info },
  BOT_TOKEN_ISSUED: { label: L("sysAuditType", "BOT_TOKEN_ISSUED"), theme: "warning", color: STATUS_COLORS.warning },
  SPACE_CREATED: { label: L("sysAuditType", "SPACE_CREATED"), theme: "success", color: STATUS_COLORS.success },
  SPACE_UPDATED: { label: L("sysAuditType", "SPACE_UPDATED"), theme: "info", color: STATUS_COLORS.info },
  SPACE_MOVED: { label: L("sysAuditType", "SPACE_MOVED"), theme: "warning", color: STATUS_COLORS.warning },
  SPACE_PATH_CHANGED: {
    label: L("sysAuditType", "SPACE_PATH_CHANGED"),
    theme: "warning",
    color: STATUS_COLORS.warning,
  },
  SPACE_VISIBILITY_CHANGED: {
    label: L("sysAuditType", "SPACE_VISIBILITY_CHANGED"),
    theme: "warning",
    color: STATUS_COLORS.warning,
  },
  SPACE_DELETED: { label: L("sysAuditType", "SPACE_DELETED"), theme: "error", color: STATUS_COLORS.danger },
  MEMBER_ADDED: { label: L("sysAuditType", "MEMBER_ADDED"), theme: "success", color: STATUS_COLORS.success },
  MEMBER_REMOVED: { label: L("sysAuditType", "MEMBER_REMOVED"), theme: "error", color: STATUS_COLORS.danger },
  MEMBER_ROLE_CHANGED: { label: L("sysAuditType", "MEMBER_ROLE_CHANGED"), theme: "info", color: STATUS_COLORS.info },
  GIT_INSTANCE_CREATED: {
    label: L("sysAuditType", "GIT_INSTANCE_CREATED"),
    theme: "success",
    color: STATUS_COLORS.success,
  },
  GIT_INSTANCE_UPDATED: { label: L("sysAuditType", "GIT_INSTANCE_UPDATED"), theme: "info", color: STATUS_COLORS.info },
  GIT_INSTANCE_ENABLED: {
    label: L("sysAuditType", "GIT_INSTANCE_ENABLED"),
    theme: "success",
    color: STATUS_COLORS.success,
  },
  GIT_INSTANCE_DISABLED: {
    label: L("sysAuditType", "GIT_INSTANCE_DISABLED"),
    theme: "error",
    color: STATUS_COLORS.danger,
  },
  SYSTEM_VARIABLE_CREATED: {
    label: L("sysAuditType", "SYSTEM_VARIABLE_CREATED"),
    theme: "success",
    color: STATUS_COLORS.success,
  },
  SYSTEM_VARIABLE_UPDATED: {
    label: L("sysAuditType", "SYSTEM_VARIABLE_UPDATED"),
    theme: "info",
    color: STATUS_COLORS.info,
  },
  SYSTEM_VARIABLE_DELETED: {
    label: L("sysAuditType", "SYSTEM_VARIABLE_DELETED"),
    theme: "error",
    color: STATUS_COLORS.danger,
  },
  SYSTEM_RUNNER_CREATED: {
    label: L("sysAuditType", "SYSTEM_RUNNER_CREATED"),
    theme: "success",
    color: STATUS_COLORS.success,
  },
  SYSTEM_RUNNER_UPDATED: {
    label: L("sysAuditType", "SYSTEM_RUNNER_UPDATED"),
    theme: "info",
    color: STATUS_COLORS.info,
  },
  SYSTEM_RUNNER_STATUS_CHANGED: {
    label: L("sysAuditType", "SYSTEM_RUNNER_STATUS_CHANGED"),
    theme: "warning",
    color: STATUS_COLORS.warning,
  },
  SYSTEM_RUNNER_DELETED: {
    label: L("sysAuditType", "SYSTEM_RUNNER_DELETED"),
    theme: "error",
    color: STATUS_COLORS.danger,
  },
  SYSTEM_RUNNER_TOKEN_RENEWED: {
    label: L("sysAuditType", "SYSTEM_RUNNER_TOKEN_RENEWED"),
    theme: "warning",
    color: STATUS_COLORS.warning,
  },
  PROJECT_ARCHIVED: { label: L("sysAuditType", "PROJECT_ARCHIVED"), theme: "primary" },
  PROJECT_UNARCHIVED: { label: L("sysAuditType", "PROJECT_UNARCHIVED"), theme: "primary" },
  PROJECT_UPDATED: { label: L("sysAuditType", "PROJECT_UPDATED"), theme: "info", color: STATUS_COLORS.info },
  PROJECT_VISIBILITY_CHANGED: {
    label: L("sysAuditType", "PROJECT_VISIBILITY_CHANGED"),
    theme: "info",
    color: STATUS_COLORS.info,
  },
  PROJECT_PATH_CHANGED: {
    label: L("sysAuditType", "PROJECT_PATH_CHANGED"),
    theme: "warning",
    color: STATUS_COLORS.warning,
  },
  PROJECT_AVATAR_CHANGED: {
    label: L("sysAuditType", "PROJECT_AVATAR_CHANGED"),
    theme: "info",
    color: STATUS_COLORS.info,
  },
  PROJECT_DELETED: { label: L("sysAuditType", "PROJECT_DELETED"), theme: "error", color: STATUS_COLORS.danger },
  PIPELINE_ADVANCED: { label: L("sysAuditType", "PIPELINE_ADVANCED"), theme: "warning", color: STATUS_COLORS.warning },
  PIPELINE_CANCELED: { label: L("sysAuditType", "PIPELINE_CANCELED"), theme: "warning", color: STATUS_COLORS.warning },
  PIPELINE_CANCEL_ORPHANED: {
    label: L("sysAuditType", "PIPELINE_CANCEL_ORPHANED"),
    theme: "error",
    color: STATUS_COLORS.danger,
  },
  PIPELINE_RERUN: { label: L("sysAuditType", "PIPELINE_RERUN"), theme: "warning", color: STATUS_COLORS.warning },
  JOB_CANCELED: { label: L("sysAuditType", "JOB_CANCELED"), theme: "warning", color: STATUS_COLORS.warning },
  JOB_RETRIED: { label: L("sysAuditType", "JOB_RETRIED"), theme: "warning", color: STATUS_COLORS.warning },
  HOLDOUT_PIPELINE_SYNCED: {
    label: L("sysAuditType", "HOLDOUT_PIPELINE_SYNCED"),
    theme: "info",
    color: STATUS_COLORS.info,
  },
  HOLDOUT_PIPELINE_DELETED: {
    label: L("sysAuditType", "HOLDOUT_PIPELINE_DELETED"),
    theme: "error",
    color: STATUS_COLORS.danger,
  },
} satisfies Record<SysAuditType, EnumItem>;

const SYS_AUDIT_OBJECT_TYPE: Record<SysAuditObjectType, EnumItem> = {
  ACCOUNT: { label: L("sysAuditObjectType", "ACCOUNT"), theme: "success", color: STATUS_COLORS.success },
  SPACE: { label: L("sysAuditObjectType", "SPACE"), theme: "info", color: "#8b5cf6" },
  MEMBER: { label: L("sysAuditObjectType", "MEMBER"), theme: "warning", color: STATUS_COLORS.warning },
  PROJECT: { label: L("sysAuditObjectType", "PROJECT"), theme: "info", color: STATUS_COLORS.info },
  GIT_INSTANCE: { label: L("sysAuditObjectType", "GIT_INSTANCE"), theme: "info", color: "#0891b2" },
  SYSTEM_VARIABLE: { label: L("sysAuditObjectType", "SYSTEM_VARIABLE"), theme: "warning", color: "#a855f7" },
  RUNNER: { label: L("sysAuditObjectType", "RUNNER"), theme: "info", color: "#6366f1" },
  PIPELINE: { label: L("sysAuditObjectType", "PIPELINE"), theme: "info", color: "#2563eb" },
  JOB: { label: L("sysAuditObjectType", "JOB"), theme: "info", color: "#7c3aed" },
} satisfies Record<SysAuditObjectType, EnumItem>;

const ISSUED_CREDENTIAL_SUBJECT_TYPE: Record<IssuedCredentialSubjectType, EnumItem> = {
  WEBHOOK: { label: L("issuedCredentialSubjectType", "WEBHOOK"), theme: "info", color: "#0891b2" },
  RUNNER: { label: L("issuedCredentialSubjectType", "RUNNER"), theme: "success", color: STATUS_COLORS.success },
  ACCOUNT: { label: L("issuedCredentialSubjectType", "ACCOUNT"), theme: "warning", color: STATUS_COLORS.warning },
} satisfies Record<IssuedCredentialSubjectType, EnumItem>;

const ISSUED_CREDENTIAL_SCOPE: Record<IssuedCredentialScope, EnumItem> = {
  PROJECT: { label: L("issuedCredentialScope", "PROJECT"), theme: "info", color: STATUS_COLORS.info },
  GIT_REPO: { label: L("issuedCredentialScope", "GIT_REPO"), theme: "info", color: "#2563eb" },
  ACCOUNT: { label: L("issuedCredentialScope", "ACCOUNT"), theme: "warning", color: STATUS_COLORS.warning },
} satisfies Record<IssuedCredentialScope, EnumItem>;

const LOGIN_FAILURE_REASON: Record<LoginFailureReason, EnumItem> = {
  NOT_FOUND: { label: L("loginFailureReason", "NOT_FOUND"), theme: "default", color: STATUS_COLORS.neutral },
  PASSWORD_NOT_SET: {
    label: L("loginFailureReason", "PASSWORD_NOT_SET"),
    theme: "default",
    color: STATUS_COLORS.neutral,
  },
  BAD_PASSWORD: { label: L("loginFailureReason", "BAD_PASSWORD"), theme: "warning", color: STATUS_COLORS.warning },
  BOT_LOGIN_FORBIDDEN: {
    label: L("loginFailureReason", "BOT_LOGIN_FORBIDDEN"),
    theme: "error",
    color: STATUS_COLORS.danger,
  },
  MFA_INVALID: { label: L("loginFailureReason", "MFA_INVALID"), theme: "error", color: STATUS_COLORS.danger },
} satisfies Record<LoginFailureReason, EnumItem>;

const PIPELINE_SOURCE: Record<string, EnumItem> = {
  API: { label: L("pipelineSource", "API"), value: "api", color: autoTagBaseColor("pipelineSource:API") },
  CHAT: { label: L("pipelineSource", "CHAT"), value: "chat", color: autoTagBaseColor("pipelineSource:CHAT") },
  EXTERNAL: {
    label: L("pipelineSource", "EXTERNAL"),
    value: "external",
    color: autoTagBaseColor("pipelineSource:EXTERNAL"),
  },
  EXTERNAL_PULL_REQUEST_EVENT: {
    label: L("pipelineSource", "EXTERNAL_PULL_REQUEST_EVENT"),
    value: "external_pull_request_event",
    color: autoTagBaseColor("pipelineSource:EXTERNAL_PULL_REQUEST_EVENT"),
  },
  MERGE_REQUEST_EVENT: {
    label: L("pipelineSource", "MERGE_REQUEST_EVENT"),
    value: "merge_request_event",
    color: autoTagBaseColor("pipelineSource:MERGE_REQUEST_EVENT"),
  },
  ONDEMAND_DAST_SCAN: {
    label: L("pipelineSource", "ONDEMAND_DAST_SCAN"),
    value: "ondemand_dast_scan",
    color: autoTagBaseColor("pipelineSource:ONDEMAND_DAST_SCAN"),
  },
  ONDEMAND_DAST_VALIDATION: {
    label: L("pipelineSource", "ONDEMAND_DAST_VALIDATION"),
    value: "ondemand_dast_validation",
    color: autoTagBaseColor("pipelineSource:ONDEMAND_DAST_VALIDATION"),
  },
  PARENT_PIPELINE: {
    label: L("pipelineSource", "PARENT_PIPELINE"),
    value: "parent_pipeline",
    color: autoTagBaseColor("pipelineSource:PARENT_PIPELINE"),
  },
  PIPELINE: {
    label: L("pipelineSource", "PIPELINE"),
    value: "pipeline",
    color: autoTagBaseColor("pipelineSource:PIPELINE"),
  },
  PUSH: { label: L("pipelineSource", "PUSH"), value: "push", color: autoTagBaseColor("pipelineSource:PUSH") },
  SCHEDULE: {
    label: L("pipelineSource", "SCHEDULE"),
    value: "schedule",
    color: autoTagBaseColor("pipelineSource:SCHEDULE"),
  },
  SECURITY_ORCHESTRATION_POLICY: {
    label: L("pipelineSource", "SECURITY_ORCHESTRATION_POLICY"),
    value: "security_orchestration_policy",
    color: autoTagBaseColor("pipelineSource:SECURITY_ORCHESTRATION_POLICY"),
  },
  TRIGGER: {
    label: L("pipelineSource", "TRIGGER"),
    value: "trigger",
    color: autoTagBaseColor("pipelineSource:TRIGGER"),
  },
  WEB: { label: L("pipelineSource", "WEB"), value: "web", color: autoTagBaseColor("pipelineSource:WEB") },
  WEBIDE: { label: L("pipelineSource", "WEBIDE"), value: "webide", color: autoTagBaseColor("pipelineSource:WEBIDE") },
} satisfies Record<string, EnumItem>;

const CI_VARIABLE_SCOPE: Record<string, EnumItem> = {
  SYSTEM: { label: L("ciVariableScope", "SYSTEM") },
  PROJECT: { label: L("ciVariableScope", "PROJECT") },
  GIT_REPO: { label: L("ciVariableScope", "GIT_REPO") },
} satisfies Record<string, EnumItem>;

const ACTIVITY_WEBHOOK_EVENT: Record<string, EnumItem> = {
  push: { label: L("activityWebhookEvent", "push"), color: "#2563eb" },
  tag_created: { label: L("activityWebhookEvent", "tag_created"), color: "#0891b2" },
  tag_removed: { label: L("activityWebhookEvent", "tag_removed"), color: "#d97706" },
  merge_request_opened: { label: L("activityWebhookEvent", "merge_request_opened"), color: "#7c3aed" },
  merge_request_updated: { label: L("activityWebhookEvent", "merge_request_updated"), color: "#7c3aed" },
  merge_request_merged: { label: L("activityWebhookEvent", "merge_request_merged"), color: "#7c3aed" },
  command: { label: L("activityWebhookEvent", "command"), color: "#475569" },
} satisfies Record<string, EnumItem>;

const GIT_EVENT_DECISION: Record<GitEventDecision, EnumItem> = {
  OK: { label: L("gitEventDecision", "OK"), theme: "success" },
  FILTERED: { label: L("gitEventDecision", "FILTERED"), theme: "info" },
  IGNORED: { label: L("gitEventDecision", "IGNORED"), theme: "info" },
  DISABLED: { label: L("gitEventDecision", "DISABLED"), theme: "warning" },
  TOKEN_STALE: { label: L("gitEventDecision", "TOKEN_STALE"), theme: "error" },
  BOUND_MISMATCH: { label: L("gitEventDecision", "BOUND_MISMATCH"), theme: "error" },
  INVALID: { label: L("gitEventDecision", "INVALID"), theme: "error" },
  FAILED: { label: L("gitEventDecision", "FAILED"), theme: "error" },
} satisfies Record<GitEventDecision, EnumItem>;

const GIT_CLONE_TYPE = {
  ssh: { label: L("gitCloneType", "ssh"), theme: "success" },
  http: { label: L("gitCloneType", "http"), theme: "warning" },
  https: { label: L("gitCloneType", "https"), theme: "info" },
} as const satisfies Record<string, EnumItem>;

const SSH_KEY_ALGORITHM = {
  RSA: { label: L("sshKeyAlgorithm", "RSA") },
  ECDSA: { label: L("sshKeyAlgorithm", "ECDSA") },
  ED25519: { label: L("sshKeyAlgorithm", "ED25519") },
  ED448: { label: L("sshKeyAlgorithm", "ED448") },
} as const satisfies Record<SshKeyAlgorithm, EnumItem>;

const JOB_ARTIFACT_TYPE = {
  ARCHIVE: { label: L("jobArtifactType", "ARCHIVE") },
  UNKNOWN: { label: L("jobArtifactType", "UNKNOWN") },
} as const satisfies Record<JobArtifactType, EnumItem>;

export const ENUMS = {
  visibility: VISIBILITY,
  projectRole: PROJECT_ROLE,
  projectSpaceRole: PROJECT_SPACE_ROLE,
  runnerAccessLevel: RUNNER_ACCESS_LEVEL,
  gitInstanceKind: GIT_INSTANCE_KIND,
  ciVariableKind: CI_VARIABLE_KIND,
  tier: TIER,
  accountKind: ACCOUNT_KIND,
  pipelineStatus: PIPELINE_STATUS,
  stageStatus: STAGE_STATUS,
  systemInfoSensitivity: SYSTEM_INFO_SENSITIVITY,
  issuedCredentialSubjectType: ISSUED_CREDENTIAL_SUBJECT_TYPE,
  issuedCredentialScope: ISSUED_CREDENTIAL_SCOPE,
  jobAttemptStatus: JOB_ATTEMPT_STATUS,
  activityType: ACTIVITY_TYPE,
  operationAction: OPERATION_ACTION,
  operationOutcome: OPERATION_OUTCOME,
  operationSeverity: OPERATION_SEVERITY,
  activityObjectType: ACTIVITY_OBJECT_TYPE,
  actorType: ACTOR_TYPE,
  pipelineSource: PIPELINE_SOURCE,
  ciVariableScope: CI_VARIABLE_SCOPE,
  activityWebhookEvent: ACTIVITY_WEBHOOK_EVENT,
  namespaceFlag: NAMESPACE_FLAG,
  online: ONLINE,
  locked: LOCKED,
  runnerMaintenance: RUNNER_MAINTENANCE,
  masked: MASKED,
  enabled: ENABLED,
  accountStatus: ACCOUNT_STATUS,
  mfaEnabled: MFA_ENABLED,
  archived: ARCHIVED,
  deleted: DELETED,
  gitRefKind: GIT_REF_KIND,
  protectedRefMatchType: PROTECTED_REF_MATCH_TYPE,
  sysAuditType: SYS_AUDIT_TYPE,
  sysAuditObjectType: SYS_AUDIT_OBJECT_TYPE,
  loginFailureReason: LOGIN_FAILURE_REASON,
  gitEventDecision: GIT_EVENT_DECISION,
  gitCloneType: GIT_CLONE_TYPE,
  sshKeyAlgorithm: SSH_KEY_ALGORITHM,
  jobArtifactType: JOB_ARTIFACT_TYPE,
} as const;

export { enumLabel };
export type { EnumItem, EnumItemWithIcon, EnumTone, EnumValue, BooleanKey } from "@/domain/enums";
