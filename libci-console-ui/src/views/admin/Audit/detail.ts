/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Component, VNode } from "vue";
import { h } from "vue";
import type { SysAuditAdminVO, SysAuditObjectType } from "@/api/schema";
import type { EnumItem } from "@/components/meta/enums";
import { enumLabel, ENUMS } from "@/components/meta/enums";
import IconLucideBox from "~icons/lucide/box";
import IconLucideFolderTree from "~icons/lucide/folder-tree";
import IconLucideGitBranch from "~icons/lucide/git-branch";
import IconLucidePlay from "~icons/lucide/play";
import IconLucideServer from "~icons/lucide/server";
import IconLucideUser from "~icons/lucide/user";
import IconLucideUsers from "~icons/lucide/users";
import IconLucideVariable from "~icons/lucide/variable";
import IconLucideWaypoints from "~icons/lucide/waypoints";
import { severityGutterStyle } from "@/components/meta/activity";
import { renderActorCell } from "@/components/business/renderActorCell";
import CopyableText from "@/shared/components/ui/CopyableText.vue";
import i18n from "@/shared/i18n";

const t = i18n.global.t;

const OBJECT_ICONS: Record<SysAuditObjectType, Component> = {
  ACCOUNT: IconLucideUser,
  SPACE: IconLucideFolderTree,
  MEMBER: IconLucideUsers,
  PROJECT: IconLucideBox,
  GIT_INSTANCE: IconLucideGitBranch,
  SYSTEM_VARIABLE: IconLucideVariable,
  RUNNER: IconLucideServer,
  PIPELINE: IconLucideWaypoints,
  JOB: IconLucidePlay,
};

interface DetailRow {
  key: string;
  label: string;
  value: string | VNode;
}

function dash(): VNode {
  return h("span", {}, "—");
}

export function renderActor(row: SysAuditAdminVO): VNode {
  return renderActorCell(row);
}

export function renderSummary(row: SysAuditAdminVO): VNode {
  return h("span", { class: "libci-stream-line" }, [
    h("span", { class: "libci-audit-gutter", style: severityGutterStyle(row.severity) }),
    h("span", { class: "libci-audit-verb" }, enumLabel(ENUMS.sysAuditType, row.type, "")),
  ]);
}

export function renderObject(row: SysAuditAdminVO): VNode {
  const type = row.objectType as SysAuditObjectType | undefined;
  const icon = type ? OBJECT_ICONS[type] : null;
  const color = type ? ENUMS.sysAuditObjectType[type]?.color : undefined;
  const name = row.objectLabel ?? row.objectId ?? "";
  return h("span", { class: "libci-audit-object-cell" }, [
    icon ? h(icon, { class: "libci-audit-object-icon", style: color ? { color } : undefined }) : null,
    h("span", { class: "libci-audit-object", title: name }, name),
  ]);
}

function detailsOf(row: SysAuditAdminVO): DetailRow[] {
  const d = (row.data ?? {}) as Record<string, unknown>;
  const rows: DetailRow[] = [];
  const str = (k: string) => (d[k] == null ? "" : String(d[k]));
  const push = (key: string, label: string, value: string) => {
    if (value) {
      rows.push({ key, label, value });
    }
  };
  const pushEnum = (key: string, label: string, value: string, options: Record<string, EnumItem>) =>
    push(key, label, enumLabel(options, value, ""));
  const pushMono = (key: string, label: string, value: string) => {
    if (value) {
      rows.push({ key, label, value: h(CopyableText, { value, mono: true }) });
    }
  };
  const pushCompare = (key: string, label: string, options?: Record<string, EnumItem>) => {
    const from = options ? enumLabel(options, str("from"), "") : str("from");
    const to = options ? enumLabel(options, str("to"), "") : str("to");
    push(key, label, `${from} → ${to}`);
  };

  switch (row.type) {
    case "AUTH_LOGIN_SUCCEEDED":
    case "AUTH_PASSWORD_CHANGED":
    case "AUTH_TOKEN_RENEWED":
    case "AUTH_MFA_ENABLED":
    case "AUTH_MFA_DISABLED":
    case "ACCOUNT_ENABLED":
    case "ACCOUNT_DISABLED":
    case "ACCOUNT_PASSWORD_RESET":
    case "ACCOUNT_MFA_RESET":
    case "ACCOUNT_DELETED":
    case "BOT_TOKEN_ISSUED":
      push("username", t("enum.sysAuditObjectType.ACCOUNT"), str("username"));
      break;
    case "AUTH_LOGIN_FAILED":
      push("username", t("enum.sysAuditObjectType.ACCOUNT"), str("username"));
      pushEnum("reason", t("entity.projectActivity.props.reason.label"), str("reason"), ENUMS.loginFailureReason);
      break;
    case "ACCOUNT_CREATED":
      push("username", t("enum.sysAuditObjectType.ACCOUNT"), str("username"));
      pushEnum("kind", t("entity.projectActivity.props.category.label"), str("kind"), ENUMS.accountKind);
      break;
    case "ACCOUNT_UPDATED":
      push("username", t("enum.sysAuditObjectType.ACCOUNT"), str("username"));
      break;
    case "PERMISSION_GRANTED":
    case "PERMISSION_REVOKED":
    case "PERMISSION_SET": {
      const permissions = Array.isArray(d.permissions) ? (d.permissions as string[]) : [];
      push("permissions", t("entity.projectActivity.props.changes.label"), permissions.join("、"));
      break;
    }
    case "MEMBER_ADDED":
      pushMono("memberId", t("entity.projectActivity.props.memberId.label"), str("memberId"));
      push("spaceName", t("enum.sysAuditObjectType.SPACE"), str("spaceName"));
      pushEnum("role", t("entity.projectActivity.props.role.label"), str("role"), ENUMS.projectSpaceRole);
      break;
    case "MEMBER_REMOVED":
      pushMono("memberId", t("entity.projectActivity.props.memberId.label"), str("memberId"));
      push("spaceName", t("enum.sysAuditObjectType.SPACE"), str("spaceName"));
      break;
    case "MEMBER_ROLE_CHANGED":
      pushMono("memberId", t("entity.projectActivity.props.memberId.label"), str("memberId"));
      push("spaceName", t("enum.sysAuditObjectType.SPACE"), str("spaceName"));
      push(
        "role",
        t("entity.projectActivity.props.role.label"),
        `${enumLabel(ENUMS.projectSpaceRole, str("roleFrom"), "")} → ${enumLabel(ENUMS.projectSpaceRole, str("roleTo"), "")}`,
      );
      break;
    case "SPACE_CREATED":
      push("name", t("entity.projectActivity.props.name.label"), str("name"));
      pushEnum("visibility", t("entity.projectActivity.props.visibility.label"), str("visibility"), ENUMS.visibility);
      break;
    case "SPACE_UPDATED":
    case "SPACE_DELETED":
      push("name", t("entity.projectActivity.props.name.label"), str("name"));
      break;
    case "SPACE_MOVED":
    case "SPACE_PATH_CHANGED":
      push("fromTo", t("entity.projectActivity.props.path.label"), `${str("from")} → ${str("to")}`);
      break;
    case "SPACE_VISIBILITY_CHANGED":
    case "PROJECT_VISIBILITY_CHANGED":
      pushCompare("visibility", t("entity.projectActivity.props.visibility.label"), ENUMS.visibility);
      break;
    case "GIT_INSTANCE_CREATED":
      push("name", t("entity.projectActivity.props.name.label"), str("name"));
      pushEnum("kind", t("entity.projectActivity.props.category.label"), str("kind"), ENUMS.gitInstanceKind);
      break;
    case "GIT_INSTANCE_UPDATED":
    case "GIT_INSTANCE_ENABLED":
    case "GIT_INSTANCE_DISABLED":
    case "PROJECT_UPDATED":
    case "PROJECT_ARCHIVED":
    case "PROJECT_UNARCHIVED":
    case "PROJECT_AVATAR_CHANGED":
      push("name", t("entity.projectActivity.props.name.label"), str("name"));
      break;
    case "PROJECT_PATH_CHANGED":
      push("fromTo", t("entity.projectActivity.props.path.label"), `${str("from")} → ${str("to")}`);
      break;
    case "PROJECT_DELETED":
      push("name", t("entity.projectActivity.props.name.label"), str("name"));
      push("path", t("entity.projectActivity.props.path.label"), str("path"));
      break;
    case "SYSTEM_VARIABLE_CREATED":
    case "SYSTEM_VARIABLE_UPDATED":
      pushMono("key", t("entity.projectActivity.props.variable.label"), str("key"));
      pushEnum("masked", t("entity.projectActivity.props.masked.label"), String(Boolean(d.masked)), ENUMS.masked);
      break;
    case "SYSTEM_VARIABLE_DELETED":
      pushMono("key", t("entity.projectActivity.props.variable.label"), str("key"));
      break;
    case "SYSTEM_RUNNER_CREATED":
    case "SYSTEM_RUNNER_UPDATED":
    case "SYSTEM_RUNNER_STATUS_CHANGED":
    case "SYSTEM_RUNNER_DELETED":
      push("runnerName", t("entity.projectActivity.props.runner.label"), str("runnerName"));
      pushMono("runnerId", t("entity.projectActivity.props.runnerId.label"), str("runnerId"));
      pushEnum(
        "accessLevel",
        t("entity.projectActivity.props.accessLevel.label"),
        str("accessLevel"),
        ENUMS.runnerAccessLevel,
      );
      break;
    case "SYSTEM_RUNNER_TOKEN_RENEWED":
      push("runnerName", t("entity.projectActivity.props.runner.label"), str("runnerName"));
      pushMono("runnerId", t("entity.projectActivity.props.runnerId.label"), str("runnerId"));
      break;
    case "PIPELINE_ADVANCED":
    case "PIPELINE_CANCELED":
    case "PIPELINE_CANCEL_ORPHANED":
    case "PIPELINE_RERUN":
    case "HOLDOUT_PIPELINE_SYNCED":
    case "HOLDOUT_PIPELINE_DELETED":
      pushMono("pipelineId", t("entity.projectActivity.props.pipeline.label"), str("pipelineId"));
      break;
    case "JOB_CANCELED":
    case "JOB_RETRIED":
      push(
        "jobId",
        t("entity.projectActivity.props.job.label"),
        [str("jobId"), str("attempt")].filter(Boolean).join(" #"),
      );
      break;
    default:
      break;
  }
  return rows;
}

function metaOf(row: SysAuditAdminVO): DetailRow[] {
  const rows: DetailRow[] = [];
  const push = (key: string, label: string, value: string | number | null | undefined) => {
    if (value !== null && value !== undefined && value !== "") {
      rows.push({ key, label, value: String(value) });
    }
  };
  push("sourceIp", t("entity.projectActivity.props.sourceIp.label"), row.sourceIp);
  push("actorRef", t("entity.projectActivity.props.actorRef.label"), row.actorRef);
  if (row.objectId != null && row.objectId !== "") {
    rows.push({
      key: "objectId",
      label: t("entity.projectActivity.props.objectId.label"),
      value: h(CopyableText, { value: String(row.objectId), mono: true }),
    });
  }
  return rows;
}

export function renderDetail(row: SysAuditAdminVO): VNode {
  const rows = detailsOf(row);
  const meta = metaOf(row);
  return h("div", { class: "libci-stream-detail" }, [
    h("h3", { class: "libci-stream-detail__title" }, t("base.props.details")),
    rows.length
      ? h(
          "div",
          { class: "libci-stream-detail__list" },
          rows.map(r =>
            h("div", { key: r.key, class: "libci-stream-detail__item" }, [
              h("span", { class: "libci-stream-detail__key" }, r.label),
              h("span", { class: "libci-stream-detail__value" }, r.value),
            ]),
          ),
        )
      : dash(),
    meta.length
      ? h(
          "div",
          { class: "libci-stream-detail__meta" },
          meta.map(r =>
            h("div", { key: r.key, class: "libci-stream-detail__item" }, [
              h("span", { class: "libci-stream-detail__key" }, r.label),
              h("span", { class: "libci-stream-detail__value" }, r.value),
            ]),
          ),
        )
      : null,
  ]);
}
