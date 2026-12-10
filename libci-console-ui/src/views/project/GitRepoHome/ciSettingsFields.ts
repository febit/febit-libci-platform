/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { CiOption, ProtectedRef } from "@/api/schema";
import { DEFAULT_MATCH_TYPE } from "@/domain/protected-ref";
import { assertNever } from "@/shared/contract";
import { logger } from "@/shared/utils/logger";

// An empty `pattern` is the "not filled in yet" sentinel.
export interface CiFormState {
  configPath: string;
  defaultBranch: string;
  gitDepth: number | null;
  protectedRefs: ProtectedRef[];
  sharedEnabled: boolean;
  autoCancel: boolean;
  buildTimeout: number | null;
  keepLatestArtifact: boolean;
  autoDevops: boolean;
}

type CiField = keyof CiFormState;

interface CiBinding {
  field: CiField;
  kind: "text" | "number" | "refs" | "bool";
  fallback: boolean;
  cleared?: () => unknown;
}

/** Contract: every CiOption must be classified here; a new option must not fall through to a silent default. */
const CI_BINDING = {
  REPO_CONFIG_PATH: {
    field: "configPath",
    kind: "text",
    fallback: false,
    cleared: () => "",
  },
  REPO_DEFAULT_BRANCH: {
    field: "defaultBranch",
    kind: "text",
    fallback: false,
    cleared: () => "",
  },
  REPO_GIT_DEPTH: {
    field: "gitDepth",
    kind: "number",
    fallback: false,
    cleared: () => null,
  },
  REPO_PROTECTED_REFS: {
    field: "protectedRefs",
    kind: "refs",
    fallback: false,
    cleared: defaultProtectedRefs,
  },
  WORKFLOW_BUILD_TIMEOUT: {
    field: "buildTimeout",
    kind: "number",
    fallback: false,
    cleared: () => null,
  },
  RUNNERS_SHARED_ENABLED: {
    field: "sharedEnabled",
    kind: "bool",
    fallback: true,
  },
  WORKFLOW_AUTO_CANCEL: {
    field: "autoCancel",
    kind: "bool",
    fallback: false,
  },
  FEATURE_AUTO_DEVOPS: {
    field: "autoDevops",
    kind: "bool",
    fallback: false,
  },
  STORAGE_KEEP_LATEST_ARTIFACT: {
    field: "keepLatestArtifact",
    kind: "bool",
    fallback: true,
  },
} as const satisfies Record<CiOption, CiBinding>;

/** Mirrors CiOption.Defaults in libci-common; placeholder copy must show the exact server-side default. */
export const CI_DEFAULTS = {
  REPO_CONFIG_PATH: ".libci.yaml",
  REPO_DEFAULT_BRANCH: "main",
  REPO_GIT_DEPTH: 50,
  WORKFLOW_BUILD_TIMEOUT: 3600,
} as const satisfies Partial<Record<CiOption, string | number>>;

type KeysOfKind<T, K extends string> = { [P in keyof T]: T[P] extends { kind: K } ? P : never }[keyof T];
type FieldsOfKind<T, K extends string> = {
  [P in keyof T]: T[P] extends { kind: K; field: infer F } ? F : never;
}[keyof T];

export type BoolKey = KeysOfKind<typeof CI_BINDING, "bool">;
type BoolField = FieldsOfKind<typeof CI_BINDING, "bool">;

const CI_OPTIONS = Object.keys(CI_BINDING) as CiOption[];

export const BOOL_KEYS = CI_OPTIONS.filter(key => CI_BINDING[key].kind === "bool") as BoolKey[];

export const BOOL_BINDING = Object.fromEntries(
  BOOL_KEYS.map(key => [key, { field: CI_BINDING[key].field, fallback: CI_BINDING[key].fallback }]),
) as Record<BoolKey, { field: BoolField; fallback: boolean }>;

export const FIELD_OF_KEY = Object.fromEntries(CI_OPTIONS.map(key => [key, CI_BINDING[key].field])) as Record<
  CiOption,
  CiField
>;

export function defaultProtectedRefs(): ProtectedRef[] {
  return [{ pattern: "", matchType: DEFAULT_MATCH_TYPE }];
}

export function parseProtectedRefs(v: unknown): ProtectedRef[] {
  if (v == null) {
    return defaultProtectedRefs();
  }
  let arr: unknown = v;
  if (typeof v === "string") {
    try {
      arr = JSON.parse(v);
    } catch (e) {
      // Legacy bad data must not break the page: a throw would interrupt onSuccess, so fall back to the default.
      logger.warn("ciSettings", "Protected refs JSON is malformed, using empty defaults", { raw: v }, e);
      return defaultProtectedRefs();
    }
  }
  if (!Array.isArray(arr) || arr.length === 0) {
    return defaultProtectedRefs();
  }
  const refs = arr
    .filter((item): item is Record<string, unknown> => item != null && typeof item === "object" && !Array.isArray(item))
    .map(item => ({
      pattern: String(item.pattern ?? ""),
      matchType: String(item.matchType ?? DEFAULT_MATCH_TYPE) as ProtectedRef["matchType"],
    }));
  return refs.length > 0 ? refs : defaultProtectedRefs();
}

export function parseOrNull(v: unknown): number | null {
  if (v == null) {
    return null;
  }
  const n = Number(v);
  return Number.isNaN(n) ? null : n;
}

export function parseServerValue(key: CiOption, value: unknown): unknown {
  const binding = CI_BINDING[key];
  const kind = binding.kind;
  switch (kind) {
    case "refs":
      return parseProtectedRefs(value);
    case "number":
      return parseOrNull(value);
    case "bool":
      return value == null ? binding.fallback : String(value) !== "false";
    case "text":
      return value == null ? "" : String(value);
    default:
      return assertNever(kind);
  }
}

// Normalize to submission form: "" equals the server's null, and sentinel entries are filtered out.
export function normalizeSubmission(key: CiOption, value: unknown): unknown {
  const kind = CI_BINDING[key].kind;
  switch (kind) {
    case "refs": {
      const items = Array.isArray(value) ? (value as ProtectedRef[]) : parseProtectedRefs(value);
      const valid = items
        .filter(r => r != null && typeof r.pattern === "string" && r.pattern.trim())
        .map(r => ({ pattern: r.pattern, matchType: r.matchType }));
      return JSON.stringify(valid);
    }
    case "number":
      return value === "" ? null : parseOrNull(value);
    case "bool":
      return Boolean(value);
    case "text":
      return value == null || value === "" ? null : String(value);
    default:
      return assertNever(kind);
  }
}

export function isSameSubmission(key: CiOption, current: unknown, submitted: unknown): boolean {
  return normalizeSubmission(key, current) === normalizeSubmission(key, submitted);
}

// Must hand out a new object: a reused array instance would let in-place edits leak into later deletes.
export function clearedDefaults(key: CiOption): Partial<CiFormState> | undefined {
  const binding = CI_BINDING[key];
  if (!("cleared" in binding)) {
    return undefined;
  }
  return { [binding.field]: binding.cleared() } as Partial<CiFormState>;
}
