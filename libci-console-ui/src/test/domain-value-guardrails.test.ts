/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: wire unions in api/schema are the authority. Status sets, enum dictionaries and UI option tables
// enumerate the same values; a stray or missing value silently mis-gates actions or renders a raw key.
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import type { CiOption, GitEventKind, JobAttemptStatus, PipelineStatus } from "@/api/schema";
import { ENUMS, PIPELINE_STATUS_ICON, PIPELINE_STATUS_SPINNING } from "@/components/meta/enums";
import {
  JOB_ATTEMPT_CANCELABLE_STATUSES,
  JOB_ATTEMPT_DURATION_LIVE_STATUSES,
  JOB_ATTEMPT_LIVE_STATUSES,
  JOB_ATTEMPT_PENDING_STATUSES,
  JOB_ATTEMPT_RETRYABLE_STATUSES,
  JOB_ATTEMPT_TERMINAL_STATUSES,
  jobRag,
  PIPELINE_ACTIVE_STATUSES,
  PIPELINE_RETRYABLE_STATUSES,
  PIPELINE_TERMINAL_STATUSES,
  pipelineRag,
} from "@/domain/pipeline";
import {
  eventBoxesOf,
  MERGE_REQUEST_ACTIONS,
  MERGE_REQUEST_BOX,
  WEBHOOK_EVENT_BOXES,
  WEBHOOK_EVENT_LABELS,
  withEventBoxes,
} from "@/domain/webhook-events";
import {
  BOOL_BINDING,
  BOOL_KEYS,
  FIELD_OF_KEY,
  normalizeSubmission,
  parseServerValue,
} from "@/views/project/GitRepoHome/ciSettingsFields";
import type { AstNode } from "./scan";
import { eachNode, parseScript, readSource, relPath, SRC, walkSource } from "./scan";

// A literal union in a schema file is the only place a wire value is declared; everything else is a copy.
function wireValues(file: string, typeName: string): string[] {
  const code = readSource(join(SRC, file));
  const values: string[] = [];
  eachNode(parseScript(code), node => {
    const alias = node as AstNode;
    if (alias.type !== "TSTypeAliasDeclaration" || alias.id?.name !== typeName) {
      return;
    }
    eachNode(alias, child => {
      if (child.type === "StringLiteral" && typeof child.value === "string") {
        values.push(child.value);
      }
    });
  });
  return values;
}

function sameSetDiff(actual: Iterable<string>, expected: readonly string[]): string[] {
  const left = [...actual].sort();
  const right = [...expected].sort();
  return left.length === right.length && left.every((value, i) => value === right[i])
    ? []
    : [`实际 [${left.join(",")}]，期望 [${right.join(",")}]`];
}

function strayValues(actual: Iterable<string>, allowed: Iterable<string>): string[] {
  const set = new Set(allowed);
  return [...actual].filter(value => !set.has(value));
}

const REPO_ROOT = join(SRC, "../..");

function realtimeMethodOf(file: string, constant: string): string | undefined {
  const source = readSource(join(SRC, file));
  return source.match(new RegExp(`${constant}\\s*=\\s*"([^"]+)"`))?.[1];
}

function javaAvatarOwners(source: string): Map<string, string> {
  const body = source.slice(source.indexOf("enum AvatarOwner {"), source.indexOf("\n    ;"));
  const owners = new Map<string, string>();
  for (const match of body.matchAll(/^\s*([A-Z][A-Z_]*)\("([^"]+)"\),$/gm)) {
    owners.set(match[1]!, match[2]!);
  }
  return owners;
}

function javaRegisteredAvatarOwners(source: string): string[] {
  const block = source.match(/Map\.of\(([\s\S]*?)\n\s*\);/)?.[1] ?? "";
  return [...block.matchAll(/AvatarOwner\.([A-Z][A-Z_]*)/g)].map(match => match[1]!);
}

function avatarEndpointKeys(): string[] {
  const keys: string[] = [];
  eachNode(parseScript(readSource(join(SRC, "api/avatar-endpoints.ts"))), node => {
    if (node.type !== "VariableDeclarator" || node.id?.name !== "AVATAR_ENDPOINTS") {
      return;
    }
    eachNode(node.init!, child => {
      if (
        child.type === "ObjectProperty"
        && child.key?.type === "StringLiteral"
        && typeof child.key.value === "string"
      ) {
        keys.push(child.key.value);
      }
    });
  });
  return keys;
}

const PIPELINE_STATUSES = wireValues("api/schema/pipeline.ts", "PipelineStatus");
const JOB_STATUSES = wireValues("api/schema/job-attempt.ts", "JobAttemptStatus");
const ALL_STATUSES = new Set([...PIPELINE_STATUSES, ...JOB_STATUSES]);
const WEBHOOK_ACTIONS = wireValues("api/schema/git-repo.ts", "GitEventKind");
const CI_OPTIONS = wireValues("api/schema/ci-variable.ts", "CiOption");

const RAG_LEVELS = ["red", "amber", "green", "grey", "blue"];

describe("domain value alignment guardrails", () => {
  it("scan parses all four wire unions", () => {
    expect(PIPELINE_STATUSES).toContain("retry_resetting");
    expect(PIPELINE_STATUSES.length).toBeGreaterThan(5);
    expect(JOB_STATUSES).toContain("delayed");
    expect(JOB_STATUSES.length).toBeGreaterThan(10);
    expect(WEBHOOK_ACTIONS).toContain("merge_request_merged");
    expect(WEBHOOK_ACTIONS.length).toBeGreaterThan(5);
    expect(CI_OPTIONS).toContain("REPO_PROTECTED_REFS");
    expect(CI_OPTIONS.length).toBeGreaterThan(5);
  });

  describe("execution statuses", () => {
    it("dictionaries align with wire unions (ENUMS)", () => {
      expect(sameSetDiff(Object.keys(ENUMS.pipelineStatus), PIPELINE_STATUSES), "ENUMS.pipelineStatus").toEqual([]);
      expect(sameSetDiff(Object.keys(ENUMS.jobAttemptStatus), JOB_STATUSES), "ENUMS.jobAttemptStatus").toEqual([]);
    });

    it("pipeline status groups are exhaustive and disjoint", () => {
      const terminal = [...PIPELINE_TERMINAL_STATUSES];
      const active = new Set<string>(PIPELINE_ACTIVE_STATUSES);
      expect(
        terminal.filter(status => active.has(status)),
        "terminal 与 active 不得重叠",
      ).toEqual([]);
      expect(sameSetDiff([...terminal, ...active], PIPELINE_STATUSES), "pipeline 状态分类").toEqual([]);
      expect(strayValues(PIPELINE_RETRYABLE_STATUSES, PIPELINE_STATUSES), "PIPELINE_RETRYABLE_STATUSES").toEqual([]);
    });

    it("job attempt status groups are exhaustive and disjoint", () => {
      const groups = [
        new Set<string>(JOB_ATTEMPT_TERMINAL_STATUSES),
        new Set<string>(JOB_ATTEMPT_LIVE_STATUSES),
        new Set<string>(JOB_ATTEMPT_PENDING_STATUSES),
      ];
      const classified = groups.flatMap(group => [...group]);
      expect(classified.length, "terminal / live / pending 不得重叠").toBe(new Set(classified).size);
      expect(sameSetDiff(classified, JOB_STATUSES), "job attempt 状态分类").toEqual([]);
      expect(strayValues(JOB_ATTEMPT_RETRYABLE_STATUSES, JOB_STATUSES), "JOB_ATTEMPT_RETRYABLE_STATUSES").toEqual([]);
      expect(strayValues(JOB_ATTEMPT_CANCELABLE_STATUSES, JOB_STATUSES), "JOB_ATTEMPT_CANCELABLE_STATUSES").toEqual([]);
      expect(
        strayValues(JOB_ATTEMPT_DURATION_LIVE_STATUSES, JOB_STATUSES),
        "JOB_ATTEMPT_DURATION_LIVE_STATUSES",
      ).toEqual([]);
    });

    it("spinning set and icon table use valid statuses", () => {
      expect(strayValues(PIPELINE_STATUS_SPINNING, ALL_STATUSES), "PIPELINE_STATUS_SPINNING").toEqual([]);
      expect(strayValues(Object.keys(PIPELINE_STATUS_ICON), ALL_STATUSES), "PIPELINE_STATUS_ICON").toEqual([]);
    });

    it("every valid status has a valid rag level", () => {
      for (const status of PIPELINE_STATUSES) {
        expect(RAG_LEVELS).toContain(pipelineRag(status as PipelineStatus));
      }
      for (const status of JOB_STATUSES) {
        expect(RAG_LEVELS).toContain(jobRag(status as JobAttemptStatus));
      }
    });
  });

  describe("view layer does not re-register domain mappings", () => {
    const viewFiles = () =>
      walkSource({ include: /\.(?:ts|vue)$/ }).filter(file => {
        const rel = relPath(file);
        return rel.startsWith("components/") || rel.startsWith("views/");
      });

    it("scan covers view layer sources", () => {
      const rels = viewFiles().map(relPath);
      expect(rels.some(rel => rel.startsWith("components/pipeline/"))).toBe(true);
      expect(rels.some(rel => rel.startsWith("views/project/"))).toBe(true);
    });

    it("pipeline status-to-icon mapping is registered once in enums", () => {
      const violations: string[] = [];
      for (const file of viewFiles()) {
        const raw = readSource(file);
        if (!/switch\s*\(/.test(raw)) {
          continue;
        }
        // Match any case label inside a status switch; binding to wireValues would itself hardcode
        // the current set and go blind the moment the backend adds a status.
        const cases = [...raw.matchAll(/\bcase\s+"([a-z_]+)":/g)]
          .map(m => m[1]!)
          .filter(value => ALL_STATUSES.has(value));
        if (!cases.length) {
          continue;
        }
        const returnsIcon = /return\s+IconLucide(?:Check|X|CircleSlash|Loader)/.test(raw);
        if (returnsIcon) {
          violations.push(`${relPath(file)} → ${[...new Set(cases)].join(",")}`);
        }
      }
      expect(
        violations,
        `视图层重复登记状态图标（应走 pipelineStatusMeta / PIPELINE_STATUS_ICON）：\n${violations.join("\n")}`,
      ).toEqual([]);
    });
  });

  describe("webhook events", () => {
    it("event dictionary aligns with wire union", () => {
      expect(
        sameSetDiff(Object.keys(ENUMS.activityWebhookEvent), WEBHOOK_ACTIONS),
        "ENUMS.activityWebhookEvent",
      ).toEqual([]);
    });

    it("checkboxes, captions and MR groups use valid actions", () => {
      expect(strayValues(WEBHOOK_EVENT_BOXES, WEBHOOK_ACTIONS), "WEBHOOK_EVENT_BOXES").toEqual([]);
      expect(WEBHOOK_EVENT_BOXES).toContain(MERGE_REQUEST_BOX);
      expect(sameSetDiff(Object.keys(WEBHOOK_EVENT_LABELS), WEBHOOK_EVENT_BOXES), "WEBHOOK_EVENT_LABELS").toEqual([]);
      expect(strayValues(MERGE_REQUEST_ACTIONS, WEBHOOK_ACTIONS), "MERGE_REQUEST_ACTIONS").toEqual([]);
      expect(
        sameSetDiff(
          MERGE_REQUEST_ACTIONS,
          WEBHOOK_ACTIONS.filter(action => action.startsWith("merge_request_")),
        ),
        "MERGE_REQUEST_ACTIONS",
      ).toEqual([]);
    });

    it("event boxes round-trip all actions", () => {
      const actions = WEBHOOK_ACTIONS as GitEventKind[];
      expect(new Set(withEventBoxes(actions, eventBoxesOf(actions)))).toEqual(new Set(actions));
    });
  });

  describe("ci option mappings", () => {
    it("form field mapping covers all CiOption values", () => {
      expect(sameSetDiff(Object.keys(FIELD_OF_KEY), CI_OPTIONS), "FIELD_OF_KEY").toEqual([]);
    });

    it("boolean tables agree and align with field mapping", () => {
      expect(sameSetDiff(BOOL_KEYS, Object.keys(BOOL_BINDING)), "BOOL_KEYS / BOOL_BINDING").toEqual([]);
      expect(strayValues(BOOL_KEYS, CI_OPTIONS), "BOOL_KEYS").toEqual([]);
      for (const key of BOOL_KEYS) {
        expect(FIELD_OF_KEY[key], `${key} 的字段映射与布尔绑定不一致`).toBe(BOOL_BINDING[key].field);
      }
    });

    it("server read and submission normalization never throw", () => {
      for (const key of CI_OPTIONS) {
        expect(() => parseServerValue(key as CiOption, null), `${key} parseServerValue`).not.toThrow();
        expect(() => normalizeSubmission(key as CiOption, null), `${key} normalizeSubmission`).not.toThrow();
      }
    });
  });
});

describe("realtime error notification method names", () => {
  const javaMethod = realtimeMethodOf(
    "../../libci-console/src/main/java/org/febit/libci/platform/console/realtime/handlers/RealtimeRpcErrors.java",
    "METHOD_ERROR_NOTIFY",
  );
  const tsMethod = realtimeMethodOf("stores/realtime.ts", "NOTIFY_ERRORS");

  it("both method names are parsed", () => {
    expect(javaMethod).toBeTruthy();
    expect(tsMethod).toBeTruthy();
  });

  it("backend method name matches frontend constant", () => {
    expect(tsMethod).toBe(javaMethod);
  });
});

describe("avatar owner registrations", () => {
  const owners = javaAvatarOwners(
    readSource(join(REPO_ROOT, "libci-console/src/main/java/org/febit/libci/platform/console/avatar/AvatarOwner.java")),
  );
  const registered = javaRegisteredAvatarOwners(
    readSource(
      join(REPO_ROOT, "libci-console/src/main/java/org/febit/libci/platform/console/avatar/AvatarBindings.java"),
    ),
  );
  const kindValues = wireValues("api/schema/avatar.ts", "AvatarKind");
  const endpointKeys = avatarEndpointKeys();

  it("all four lists are parsed and non-empty", () => {
    expect(owners.size).toBeGreaterThanOrEqual(3);
    expect(registered).toContain("ACCOUNT");
    expect(kindValues).toContain("project-space");
    expect(endpointKeys).toContain("project-space");
  });

  it("java binding table covers enum without duplicates", () => {
    expect(registered.filter(name => !owners.has(name))).toEqual([]);
    expect(new Set(registered).size).toBe(registered.length);
    expect(
      sameSetDiff(
        registered.map(name => owners.get(name)!),
        [...owners.values()],
      ),
    ).toEqual([]);
  });

  it("java enum, frontend union and endpoint table agree", () => {
    expect(sameSetDiff(kindValues, [...owners.values()])).toEqual([]);
    expect(sameSetDiff(endpointKeys, [...owners.values()])).toEqual([]);
  });
});
