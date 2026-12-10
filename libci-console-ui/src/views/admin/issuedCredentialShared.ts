/*
 * Copyright 2026-present febit.org (support@febit.org)
 * SPDX-License-Identifier: Apache-2.0
 */
import type { IssuedCredentialAdminVO, IssuedCredentialScope, IssuedCredentialSubjectType } from "@/api/schema";
import type { Component } from "vue";
import { h } from "vue";
import type { EnumItem } from "@/domain/enums";
import IconLucideBox from "~icons/lucide/box";
import IconLucideFolderGit2 from "~icons/lucide/folder-git-2";
import IconLucideServer from "~icons/lucide/server";
import IconLucideUsers from "~icons/lucide/users";
import IconLucideWebhook from "~icons/lucide/webhook";
import GitRepoDisplay from "@/components/git/GitRepoDisplay.vue";
import ProjectDisplay from "@/components/project/ProjectDisplay.vue";
import RunnerDisplay from "@/components/runner/RunnerDisplay.vue";
import { ENUMS } from "@/components/meta/enums";
import CopyableText from "@/shared/components/ui/CopyableText.vue";

type EntityType = IssuedCredentialSubjectType | IssuedCredentialScope;

const ENTITY_ICONS: Record<EntityType, Component> = {
  WEBHOOK: IconLucideWebhook,
  RUNNER: IconLucideServer,
  ACCOUNT: IconLucideUsers,
  PROJECT: IconLucideBox,
  GIT_REPO: IconLucideFolderGit2,
};

export function entityLabel<T extends EntityType>(
  type: T | null | undefined,
  id: string | null | undefined,
  options: Record<T, EnumItem>,
): string {
  return type ? `${options[type].label()} ${id ?? ""}` : "—";
}

function renderEntityRef<T extends EntityType>(
  type: T | null | undefined,
  id: string | null | undefined,
  options: Record<T, EnumItem>,
) {
  const item = type ? options[type] : undefined;
  if (!item) {
    return h("span", { class: "libci-muted" }, "—");
  }
  const icon = type ? ENTITY_ICONS[type] : undefined;
  return h("span", { class: "libci-issued-entity", title: entityLabel(type, id, options) }, [
    icon ? h(icon, { size: 14, style: { color: item.color }, class: "libci-issued-entity__icon" }) : null,
    h(CopyableText, { value: id ?? "", mono: true }),
  ]);
}

export function numericId(value: string | null | undefined): number | null {
  if (value == null) {
    return null;
  }
  const parsed = Number(value);
  return Number.isSafeInteger(parsed) ? parsed : null;
}

export function renderCredentialEntityCell(row: IssuedCredentialAdminVO, field: "subject" | "scope") {
  if (field === "subject") {
    if (row.subjectType === "RUNNER" && row.runner) {
      return h(RunnerDisplay, { runner: row.runner });
    }
    return renderEntityRef(row.subjectType, row.subjectId, ENUMS.issuedCredentialSubjectType);
  }
  const scopeNumericId = numericId(row.scopeId);
  if (row.scopeType === "PROJECT" && (row.project || scopeNumericId != null)) {
    return h(ProjectDisplay, { project: row.project, fallbackId: scopeNumericId });
  }
  if (row.scopeType === "GIT_REPO" && row.gitRepo) {
    return h(GitRepoDisplay, { repo: row.gitRepo, link: false });
  }
  return renderEntityRef(row.scopeType, row.scopeId, ENUMS.issuedCredentialScope);
}

export type CredentialStatus = "revoked" | "expired" | "active";

export function credentialStatusOf(row: IssuedCredentialAdminVO): CredentialStatus {
  if (row.revokedAt) {
    return "revoked";
  }
  return isExpired(row) ? "expired" : "active";
}

export function isExpired(row: IssuedCredentialAdminVO): boolean {
  return row.expiresAt ? Date.parse(row.expiresAt) < Date.now() : false;
}
