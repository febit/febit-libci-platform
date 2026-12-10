/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// Contract: mirrors backend org.febit.libci.platform.common.validation (charset / length limits / bounds); changing either side requires the other.

import type { FieldRule } from "@/shared/form/useFormModel";
import { isCommitId } from "@/shared/utils/ids";
import i18n from "@/shared/i18n";

export type { FieldRule, FieldRuleContext, FieldValidator, FormSchema } from "@/shared/form/useFormModel";

export const MAX_NAME_LENGTH = 120;
export const MAX_DESC_LENGTH = 240;
export const MAX_SLUG_LENGTH = 120;
export const MAX_NAMESPACE_LENGTH = 64;
export const MAX_RUNNER_DESC_LENGTH = 1000;
export const MAX_RUNNER_TAG_COUNT = 100;
export const MAX_GIT_URL_LENGTH = 240;
export const MAX_GIT_REF_LENGTH = 128;
export const MAX_CMDB_UID_LENGTH = 64;
export const MAX_GIT_INSTANCE_URL_LENGTH = 120;
export const MAX_GIT_ADMIN_USERNAME_LENGTH = 128;
export const MAX_OAUTH_CLIENT_ID_LENGTH = 128;
export const MAX_CREDENTIAL_SECRET_LENGTH = 512;
export const MAX_WEBHOOK_NAME_LENGTH = 64;
export const MAX_ACCOUNT_NAME_LENGTH = 64;
export const MAX_CI_VARIABLE_KEY_LENGTH = 255;

export const MAX_PASSWORD_LENGTH = 64;

export const NAME_SYMBOLS = "[](){}<>@$%&*-_=+|:.~^#!,;?";

const SLUG_PATTERN = /^[a-z0-9]+(?:-[a-z0-9]+)*$/;
const REPO_PATH_PATTERN = /^[a-z0-9]+(?:-[a-z0-9]+)*(?:\/[a-z0-9]+(?:-[a-z0-9]+)*)*$/;

const REGEX_CLASS_SPECIALS = new Set(["\\", "[", "]", "^", "-"]);

function escapeCharClass(value: string): string {
  return [...value].map(c => (REGEX_CLASS_SPECIALS.has(c) ? `\\${c}` : c)).join("");
}

const NAME_CLASS = new RegExp(`[${escapeCharClass(NAME_SYMBOLS)}\\w ]`);
const NAME_PATTERN = new RegExp(`^[a-z\\d](?:${NAME_CLASS.source}*[a-z\\d])?$`, "i");

const NAMESPACE_NAME_PATTERN = /^[\w /${}-]+$/;

export function coerceText(value: unknown): string {
  if (typeof value === "string") {
    return value;
  }
  if (value == null) {
    return "";
  }
  return String(value);
}

export function codeUnitLength(value: string): number {
  return value.length;
}

export function verifyLength(value: unknown, opts: { min?: number; max?: number; label?: string }): string | undefined {
  if (value == null) {
    return undefined;
  }
  const { min = 0, max = Infinity, label = "base.props.content" } = opts;
  const lbl = i18n.global.t(label);
  const len = codeUnitLength(coerceText(value));
  if (len < min) {
    return i18n.global.t("validation.min", { label: lbl, min });
  }
  if (len > max) {
    return i18n.global.t("validation.max.default", { label: lbl, max });
  }
  return undefined;
}

export function verifySlug(value: unknown): string | undefined {
  const slug = coerceText(value);
  if (!slug) {
    return undefined;
  }
  return SLUG_PATTERN.test(slug) ? undefined : i18n.global.t("validation.slug");
}

export function isSlug(value: string): boolean {
  return value !== "" && verifySlug(value) === undefined;
}

export function verifyRepoPath(value: unknown): string | undefined {
  const path = coerceText(value);
  if (!path) {
    return undefined;
  }
  return REPO_PATH_PATTERN.test(path) ? undefined : i18n.global.t("validation.repoPath");
}

export function isRepoPath(value: string): boolean {
  return value !== "" && verifyRepoPath(value) === undefined;
}

export function verifyName(value: unknown): string | undefined {
  const text = coerceText(value);
  if (!text) {
    return undefined;
  }
  if (codeUnitLength(text) > MAX_NAME_LENGTH) {
    return i18n.global.t("validation.max.name", { max: MAX_NAME_LENGTH });
  }
  if (/\s/.test(text.replace(/ /g, ""))) {
    return i18n.global.t("validation.whitespace.name");
  }
  if (text.includes("  ")) {
    return i18n.global.t("validation.consecutiveSpace");
  }
  if (!NAME_PATTERN.test(text)) {
    return i18n.global.t("validation.pattern.name");
  }
  return undefined;
}

export function verifyNamespaceName(value: unknown): string | undefined {
  const text = coerceText(value);
  if (!text.trim()) {
    return undefined;
  }
  if (codeUnitLength(text) > MAX_NAMESPACE_LENGTH) {
    return i18n.global.t("validation.max.namespaceName", { max: MAX_NAMESPACE_LENGTH });
  }
  if (/^ | $/.test(text)) {
    return i18n.global.t("validation.edge.namespaceName");
  }
  if (/^-+$/.test(text)) {
    return i18n.global.t("validation.hyphen.namespaceName");
  }
  if (!NAMESPACE_NAME_PATTERN.test(text)) {
    return i18n.global.t("validation.pattern.namespaceName");
  }
  return undefined;
}

export function slugify(input: string): string {
  return input
    .toLowerCase()
    .trim()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "")
    .slice(0, MAX_SLUG_LENGTH)
    .replace(/-+$/g, "");
}

export function deriveSlug(name: string): string | null {
  const slug = slugify(name);
  return slug || null;
}

export function requiredText(label: string): FieldRule {
  return {
    required: true,
    validate: value => {
      if (coerceText(value).trim()) {
        return undefined;
      }
      return i18n.global.t("validation.required.text", { label: i18n.global.t(label) });
    },
  };
}

export function requiredValue(label: string): FieldRule {
  return {
    required: true,
    validate: value => {
      if (value == null || value === "") {
        return i18n.global.t("validation.required.select", { label: i18n.global.t(label) });
      }
      return undefined;
    },
  };
}

export function requiredArray(label: string): FieldRule {
  return {
    required: true,
    validate: value => {
      if (Array.isArray(value) && value.length > 0) {
        return undefined;
      }
      return i18n.global.t("validation.required.multi", { label: i18n.global.t(label) });
    },
  };
}

export function maxLength(max: number, label = "base.props.content"): FieldRule {
  return {
    required: false,
    validate: value => verifyLength(value, { max, label }),
  };
}

export function slug(): FieldRule {
  return {
    required: false,
    validate: verifySlug,
  };
}

export function repoPath(): FieldRule {
  return {
    required: false,
    validate: verifyRepoPath,
  };
}

export function name(): FieldRule {
  return {
    required: false,
    validate: verifyName,
  };
}

export function namespaceName(): FieldRule {
  return {
    required: false,
    validate: verifyNamespaceName,
  };
}

export function verifyGitRef(value: unknown): string | undefined {
  const ref = coerceText(value).trim();
  if (!ref || !isCommitId(ref)) {
    return undefined;
  }
  return i18n.global.t("validation.ref.commit");
}

/** A ref slot takes only a branch or tag name, never a commit id. */
export function gitRef(): FieldRule {
  return {
    required: false,
    validate: verifyGitRef,
  };
}

/** Element count, mirroring the backend's `@Size` on `List<String> tags`. */
export function maxCount(max: number, label = "base.props.tags"): FieldRule {
  return {
    required: false,
    validate: value => {
      if (!Array.isArray(value) || value.length <= max) {
        return undefined;
      }
      return i18n.global.t("validation.max.count", { label: i18n.global.t(label), max });
    },
  };
}
