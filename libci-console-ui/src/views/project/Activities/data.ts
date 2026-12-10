/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectActivityVO } from "@/api/schema";
import type { EnumItem } from "@/components/meta/enums";
import { enumLabel, ENUMS } from "@/components/meta/enums";
import i18n from "@/shared/i18n";

const t = i18n.global.t;

export interface DetailEntry {
  key: string;
  label: string;
  kind: "text" | "mono" | "compare" | "visibility" | "roleCompare" | "tags" | "enum" | "duration" | "link" | "masked";
  value?: unknown;
  from?: string;
  to?: string;
  roles?: { from?: string[]; to?: string[] };
  enumOpts?: Record<string, EnumItem>;
}

// Must tolerate legacy rows that stored the string "active"/"archived".
export function archivedLabel(v: unknown): string {
  if (v == null) {
    return "";
  }
  if (typeof v === "boolean") {
    return enumLabel(ENUMS.archived, v ? "T" : "F");
  }
  return String(v);
}

export function payloadOf(row: ProjectActivityVO): Record<string, unknown> | null {
  const raw = row.data as unknown;
  if (raw == null || typeof raw !== "object") {
    return null;
  }
  return raw as Record<string, unknown>;
}

/** Compile-time guard: a new ProjectActivityType must be handled by buildDetails. */
function unhandledActivityType(type: undefined): undefined {
  void type;
  return undefined;
}

export function summarySuffix(row: ProjectActivityVO): string {
  const d = payloadOf(row);
  if (!d) {
    return "";
  }
  const parts: string[] = [];
  const pick = (k: string) => (k in d ? String((d as Record<string, unknown>)[k]) : "");
  const first = (v: unknown) => (Array.isArray(v) && v.length ? String(v[0]) : "");

  switch (row.type) {
    case "MEMBER_ADDED":
    case "MEMBER_REMOVED":
    case "MEMBER_ROLE_CHANGED":
      if ("roleTo" in d && d.roleTo) {
        parts.push(enumLabel(ENUMS.projectRole, first(d.roleTo)));
      }
      break;
    case "PIPELINE_TRIGGERED":
    case "PIPELINE_SUCCEEDED":
    case "PIPELINE_FAILED":
    case "PIPELINE_CANCELED":
      if ("branch" in d && d.branch) {
        parts.push(pick("branch"));
      }
      break;
    case "JOB_MANUAL_CONFIRMED":
    case "JOB_MANUAL_REJECTED":
    case "JOB_RETRIED":
    case "JOB_CANCELED":
      if ("jobName" in d && d.jobName) {
        parts.push(pick("jobName"));
      }
      break;
    case "VARIABLE_CREATED":
    case "VARIABLE_UPDATED":
    case "VARIABLE_DELETED":
      if ("scope" in d && d.scope) {
        parts.push(enumLabel(ENUMS.ciVariableScope, d.scope as string));
      }
      break;
    case "RUNNER_BOUND":
    case "RUNNER_UNBOUND":
      if ("accessLevel" in d && d.accessLevel) {
        parts.push(enumLabel(ENUMS.runnerAccessLevel, d.accessLevel as string));
      }
      break;
    default:
      break;
  }
  return parts.filter(Boolean).join(" · ");
}

export function buildDetails(row: ProjectActivityVO, data: Record<string, unknown>): DetailEntry[] {
  const d = data;
  const str = (k: string) => (k in d ? String(d[k] ?? "") : "");
  const arr = (k: string): string[] => (k in d && Array.isArray(d[k]) ? (d[k] as unknown[] as string[]) : []);
  // Only when data carries an iid: older rows have none.
  const pipelineIidRow = (): DetailEntry[] =>
    d.pipelineIid != null
      ? [
          {
            key: "pipelineIid",
            label: t("entity.projectActivity.props.pipelineIid.label"),
            kind: "text",
            value: `#${str("pipelineIid")}`,
          },
        ]
      : [];

  switch (row.type) {
    case "PROJECT_CREATED":
      return [
        { key: "name", label: t("entity.projectActivity.props.name.label"), kind: "text", value: str("name") },
        {
          key: "visibility",
          label: t("entity.projectActivity.props.visibility.label"),
          kind: "visibility",
          value: str("visibility"),
        },
      ];
    case "PROJECT_UPDATED":
      return [{ key: "name", label: t("entity.projectActivity.props.name.label"), kind: "text", value: str("name") }];
    case "PROJECT_AVATAR_CHANGED":
      return [];
    case "PROJECT_PATH_CHANGED":
      return [
        {
          key: "path",
          label: t("entity.projectActivity.props.path.label"),
          kind: "compare",
          from: str("from"),
          to: str("to"),
        },
      ];
    case "PROJECT_ARCHIVED":
      return [
        {
          key: "status",
          label: t("entity.projectActivity.props.status.label"),
          kind: "text",
          value: archivedLabel(true),
        },
      ];
    case "PROJECT_UNARCHIVED":
      return [
        {
          key: "status",
          label: t("entity.projectActivity.props.status.label"),
          kind: "text",
          value: archivedLabel(false),
        },
      ];
    case "PROJECT_DELETED":
      return [];
    case "PROJECT_VISIBILITY_CHANGED":
      return [
        {
          key: "visibility",
          label: t("entity.projectActivity.props.visibility.label"),
          kind: "visibility",
          from: str("from"),
          to: str("to"),
        },
      ];
    case "PIPELINE_TRIGGERED":
      return [
        ...pipelineIidRow(),
        {
          key: "pipelineName",
          label: t("entity.projectActivity.props.pipeline.label"),
          kind: "text",
          value: str("pipelineName"),
        },
        { key: "branch", label: t("entity.projectActivity.props.branch.label"), kind: "text", value: str("branch") },
        {
          key: "trigger",
          label: t("entity.projectActivity.props.trigger.label"),
          kind: "enum",
          value: str("trigger"),
          enumOpts: ENUMS.pipelineSource,
        },
      ];
    case "PIPELINE_SUCCEEDED":
      return [
        ...pipelineIidRow(),
        {
          key: "pipelineName",
          label: t("entity.projectActivity.props.pipeline.label"),
          kind: "text",
          value: str("pipelineName"),
        },
        { key: "branch", label: t("entity.projectActivity.props.branch.label"), kind: "text", value: str("branch") },
        { key: "commit", label: t("entity.projectActivity.props.commit.label"), kind: "mono", value: str("commit") },
        { key: "du", label: t("entity.projectActivity.props.duration.label"), kind: "duration", value: d.du },
      ];
    case "PIPELINE_FAILED":
      return [
        ...pipelineIidRow(),
        {
          key: "pipelineName",
          label: t("entity.projectActivity.props.pipeline.label"),
          kind: "text",
          value: str("pipelineName"),
        },
        { key: "branch", label: t("entity.projectActivity.props.branch.label"), kind: "text", value: str("branch") },
        { key: "du", label: t("entity.projectActivity.props.duration.label"), kind: "duration", value: d.du },
      ];
    case "PIPELINE_CANCELED":
      return [
        ...pipelineIidRow(),
        {
          key: "pipelineName",
          label: t("entity.projectActivity.props.pipeline.label"),
          kind: "text",
          value: str("pipelineName"),
        },
        { key: "branch", label: t("entity.projectActivity.props.branch.label"), kind: "text", value: str("branch") },
      ];
    case "JOB_MANUAL_CONFIRMED":
    case "JOB_MANUAL_REJECTED":
    case "JOB_RETRIED":
    case "JOB_CANCELED":
      return [
        ...pipelineIidRow(),
        { key: "jobName", label: t("entity.projectActivity.props.job.label"), kind: "text", value: str("jobName") },
        {
          key: "jobIid",
          label: t("entity.projectActivity.props.jobIid.label"),
          kind: "text",
          value: d.jobIid != null ? `#${str("jobIid")}` : "",
        },
        { key: "stage", label: t("entity.projectActivity.props.stage.label"), kind: "text", value: str("stage") },
      ];
    case "MEMBER_ADDED":
      return [
        {
          key: "memberId",
          label: t("entity.projectActivity.props.memberId.label"),
          kind: "mono",
          value: str("memberId"),
        },
        {
          key: "role",
          label: t("entity.projectActivity.props.role.label"),
          kind: "tags",
          value: arr("role"),
          enumOpts: ENUMS.projectRole,
        },
      ];
    case "MEMBER_REMOVED":
      return [
        {
          key: "memberId",
          label: t("entity.projectActivity.props.memberId.label"),
          kind: "mono",
          value: str("memberId"),
        },
      ];
    case "MEMBER_ROLE_CHANGED":
      return [
        {
          key: "memberId",
          label: t("entity.projectActivity.props.memberId.label"),
          kind: "mono",
          value: str("memberId"),
        },
        {
          key: "role",
          label: t("entity.projectActivity.props.role.label"),
          kind: "roleCompare",
          roles: { from: arr("roleFrom"), to: arr("roleTo") },
        },
      ];
    case "VARIABLE_CREATED":
      return [
        { key: "key", label: t("entity.projectActivity.props.variable.label"), kind: "mono", value: str("key") },
        {
          key: "scope",
          label: t("entity.projectActivity.props.scope.label"),
          kind: "enum",
          value: str("scope"),
          enumOpts: ENUMS.ciVariableScope,
        },
        {
          key: "masked",
          label: t("entity.projectActivity.props.masked.label"),
          kind: "masked",
          value: Boolean(d.masked),
        },
      ];
    case "VARIABLE_UPDATED":
      return [
        { key: "key", label: t("entity.projectActivity.props.variable.label"), kind: "mono", value: str("key") },
        {
          key: "scope",
          label: t("entity.projectActivity.props.scope.label"),
          kind: "enum",
          value: str("scope"),
          enumOpts: ENUMS.ciVariableScope,
        },
        {
          key: "masked",
          label: t("entity.projectActivity.props.masked.label"),
          kind: "masked",
          value: Boolean(d.masked),
        },
        { key: "changes", label: t("entity.projectActivity.props.changes.label"), kind: "tags", value: arr("changes") },
      ];
    case "VARIABLE_DELETED":
      return [
        { key: "key", label: t("entity.projectActivity.props.variable.label"), kind: "mono", value: str("key") },
        {
          key: "scope",
          label: t("entity.projectActivity.props.scope.label"),
          kind: "enum",
          value: str("scope"),
          enumOpts: ENUMS.ciVariableScope,
        },
      ];
    case "SETTING_CHANGED":
      return [
        { key: "scope", label: t("entity.projectActivity.props.scope.label"), kind: "text", value: str("scope") },
        {
          key: "category",
          label: t("entity.projectActivity.props.category.label"),
          kind: "text",
          value: str("category"),
        },
        { key: "setting", label: t("feat.projectActivities.setting"), kind: "text", value: str("setting") },
        {
          key: "change",
          label: t("entity.projectActivity.props.value.label"),
          kind: "compare",
          from: str("from"),
          to: str("to"),
        },
      ];
    case "GIT_REPO_LINKED":
      return [
        {
          key: "repoPath",
          label: t("entity.projectActivity.props.gitRepo.label"),
          kind: "mono",
          value: str("repoPath"),
        },
        {
          key: "instance",
          label: t("entity.projectActivity.props.instance.label"),
          kind: "text",
          value: str("instance"),
        },
      ];
    case "GIT_REPO_UNLINKED":
      return [
        {
          key: "repoPath",
          label: t("entity.projectActivity.props.gitRepo.label"),
          kind: "mono",
          value: str("repoPath"),
        },
      ];
    case "GIT_REPO_ARCHIVED":
    case "GIT_REPO_UNARCHIVED":
      return [
        {
          key: "repoPath",
          label: t("entity.projectActivity.props.gitRepo.label"),
          kind: "mono",
          value: str("repoPath"),
        },
      ];
    case "RUNNER_BOUND":
      return [
        {
          key: "runnerName",
          label: t("entity.projectActivity.props.runner.label"),
          kind: "text",
          value: str("runnerName"),
        },
        {
          key: "runnerId",
          label: t("entity.projectActivity.props.runnerId.label"),
          kind: "mono",
          value: str("runnerId"),
        },
        {
          key: "accessLevel",
          label: t("entity.projectActivity.props.accessLevel.label"),
          kind: "enum",
          value: str("accessLevel"),
          enumOpts: ENUMS.runnerAccessLevel,
        },
      ];
    case "RUNNER_UNBOUND":
      return [
        {
          key: "runnerName",
          label: t("entity.projectActivity.props.runner.label"),
          kind: "text",
          value: str("runnerName"),
        },
        {
          key: "runnerId",
          label: t("entity.projectActivity.props.runnerId.label"),
          kind: "mono",
          value: str("runnerId"),
        },
      ];
    case "GIT_WEBHOOK_CREATED":
      return [
        {
          key: "repoPath",
          label: t("entity.projectActivity.props.gitRepo.label"),
          kind: "mono",
          value: str("repoPath"),
        },
        {
          key: "eventTypes",
          label: t("entity.projectActivity.props.eventType.label"),
          kind: "tags",
          value: arr("eventTypes"),
          enumOpts: ENUMS.activityWebhookEvent,
        },
      ];
    case "GIT_WEBHOOK_UPDATED":
      return [
        {
          key: "repoPath",
          label: t("entity.projectActivity.props.gitRepo.label"),
          kind: "mono",
          value: str("repoPath"),
        },
        { key: "changes", label: t("entity.projectActivity.props.changes.label"), kind: "tags", value: arr("changes") },
      ];
    case "GIT_WEBHOOK_DELETED":
      return [
        {
          key: "repoPath",
          label: t("entity.projectActivity.props.gitRepo.label"),
          kind: "mono",
          value: str("repoPath"),
        },
      ];
    default:
      return unhandledActivityType(row.type) ?? [];
  }
}
