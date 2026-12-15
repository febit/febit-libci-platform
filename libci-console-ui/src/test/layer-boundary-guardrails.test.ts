/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: the frontend is a one-way stack (shared → api → domain → stores → composables → components → layouts
// → views); an import from a lower layer to a higher one is forbidden.
import { join } from "node:path";
import { describe, expect, it } from "vitest";

import { eachNode, parseScript, readSource, relPath, scriptOf, SRC, templateOf, walkSource } from "./scan";

// Rank = position in the stack; every directory sharing a rank is infra / assembler and must not import business code.
const RANKS: Record<string, number> = {
  shared: 0,
  validation: 0,
  directives: 0,
  config: 0,
  i18n: 0,
  styles: 0,
  api: 1,
  domain: 2,
  stores: 3,
  composables: 4,
  components: 5,
  layouts: 6,
  views: 7,
};

// Out of the stack, not audited: `router/` and `devkit/` (dev-only overlay; only assembly points may reference it).
// `test/` is excluded by walkSource itself.
const SKIPPED_DIRS = new Set(["router", "devkit"]);

// The documented cross-cutting exceptions of spec-libci-ui §2 "cross-cutting exceptions", plus the two file-level notes below.
// A new entry means a new architectural exception: update that section in the same change.
const ALLOWED: Record<string, readonly string[]> = {
  "api/client.ts": ["stores/auth", "stores/preferences"],
  "shared/auth/requestHeaders.ts": ["stores/auth"],
  "directives/v-can.ts": ["stores/access"],
  "shared/components/enum/EnumDisplay.vue": ["domain/enums"],
  "shared/components/enum/EnumDot.vue": ["domain/enums"],
  "shared/components/enum/EnumRadio.vue": ["domain/enums"],
  "shared/components/enum/EnumSelect.vue": ["domain/enums"],
  "shared/components/enum/renderEnumDisplay.ts": ["domain/enums"],
  "shared/composables/useFeedback.ts": ["domain/error-code", "stores/errorLog", "stores/message", "stores/notify"],
  "shared/composables/useHighlightTheme.ts": ["stores/preferences"],
  "shared/components/ui/LocaleSwitch.vue": ["stores/preferences"],
};

interface ModuleRef {
  value?: unknown;
}

interface ScriptNode {
  type: string;
  loc?: { start: { line: number } };
  source?: ModuleRef | null;
  callee?: { type: string };
  arguments?: Array<{ value?: unknown }>;
  importKind?: string;
  specifiers?: Array<{ importKind?: string }>;
}

/** Module directory of an import specifier: `@/x/y` and relative paths resolve, package names return null. */
function moduleDir(importer: string, specifier: string): string | null {
  let target: string;
  if (specifier.startsWith("@/")) {
    target = specifier.slice(2);
  } else if (specifier.startsWith(".")) {
    const parts = importer.split("/").slice(0, -1);
    for (const segment of specifier.split("/")) {
      if (segment === "..") {
        parts.pop();
      } else if (segment !== ".") {
        parts.push(segment);
      }
    }
    target = parts.join("/");
  } else {
    return null;
  }
  return target
    .replace(/\.vue$/, "")
    .replace(/\.ts$/, "")
    .replace(/\/index$/, "");
}

function rootDir(path: string): string {
  const [first] = path.split("/");
  return first ?? "";
}

function importedModules(code: string): Array<{ path: string; line: number }> {
  const found: Array<{ path: string; line: number }> = [];
  const visit = (node: ScriptNode): void => {
    const line = node.loc?.start.line ?? 0;
    if (
      (node.type === "ImportDeclaration"
        || node.type === "ExportNamedDeclaration"
        || node.type === "ExportAllDeclaration")
      && typeof node.source?.value === "string"
    ) {
      found.push({ path: node.source.value, line });
    }
    if (node.type === "CallExpression" && node.callee?.type === "Import") {
      const argument = node.arguments?.[0];
      if (typeof argument?.value === "string") {
        found.push({ path: argument.value, line });
      }
    }
  };
  eachNode(parseScript(code), node => visit(node as unknown as ScriptNode));
  return found;
}

const FORBIDDEN_PACKAGES = /^(?:vue|~icons\/)/;

function forbiddenPackageImports(code: string): Array<{ path: string; line: number }> {
  const found: Array<{ path: string; line: number }> = [];
  eachNode(parseScript(code), node => {
    const imported = node as unknown as ScriptNode;
    if (imported.type !== "ImportDeclaration" || typeof imported.source?.value !== "string") {
      return;
    }
    if (!FORBIDDEN_PACKAGES.test(imported.source.value)) {
      return;
    }
    const specifiers = imported.specifiers ?? [];
    const typeOnly =
      imported.importKind === "type"
      || (specifiers.length > 0 && specifiers.every(specifier => specifier.importKind === "type"));
    if (typeOnly) {
      return;
    }
    found.push({ path: imported.source.value, line: imported.loc?.start.line ?? 0 });
  });
  return found;
}

describe("layer dependency guardrails", () => {
  const files = walkSource({ include: /\.(?:ts|vue)$/ });

  it("scan covers all of src", () => {
    expect(files.length).toBeGreaterThan(400);
    expect(files.some(file => relPath(file) === "components/ui/ActionButton.vue")).toBe(true);
  });

  it("scan detects value imports but not type-only", () => {
    expect(forbiddenPackageImports("import { h } from 'vue';").map(hit => hit.path)).toEqual(["vue"]);
    expect(forbiddenPackageImports("import Icon from '~icons/lucide/check';").map(hit => hit.path)).toEqual([
      "~icons/lucide/check",
    ]);
    expect(forbiddenPackageImports("import type { Component } from 'vue';")).toEqual([]);
  });

  it("lower layers do not import upper layers", () => {
    const violations: string[] = [];

    for (const file of files) {
      const importer = relPath(file);
      const from = rootDir(importer);
      if (!(from in RANKS) || SKIPPED_DIRS.has(from)) {
        continue;
      }
      const { code, lineOffset } = scriptOf(file, readSource(file));
      if (!code.trim()) {
        continue;
      }
      for (const imported of importedModules(code)) {
        const target = moduleDir(importer, imported.path);
        if (target === null) {
          continue;
        }
        const to = rootDir(target);
        if (!(to in RANKS) || RANKS[to]! <= RANKS[from]!) {
          continue;
        }
        if (ALLOWED[importer]?.includes(target)) {
          continue;
        }
        violations.push(`${importer}:${imported.line + lineOffset} → ${imported.path}`);
      }
    }

    expect(violations, `禁止反向依赖（下层引上层 / 基建引业务）：\n${violations.join("\n")}`).toEqual([]);
  });

  // These two are dual-mode: they also serve admin/other-project hosts, so an explicit id is their contract.
  const MULTI_SCOPE_COMPONENTS = new Set(["MemberInviteDrawer", "RunnerTable"]);

  it("current-project components take no projectId prop", () => {
    const currentOnly = [
      "views/project/components/GitRepoQuickLinkDrawer.vue",
      "components/drawer/MemberEditDrawer.vue",
    ];
    const violations: string[] = [];
    for (const rel of currentOnly) {
      const code = scriptOf(join(SRC, rel), readSource(join(SRC, rel))).code;
      if (/\bprojectId\s*\??\s*:\s*number/.test(code) || /from\s+["']@\/stores\/project["']/.test(code)) {
        violations.push(rel);
      }
    }
    expect(
      violations,
      `当前项目组件应经 useProjectScope().brief 自取归属，不再收 projectId prop：\n${violations.join("\n")}`,
    ).toEqual([]);
  });

  it("current-project pages pass no project-id", () => {
    const violations: string[] = [];
    for (const file of walkSource({ include: /\.vue$/ })) {
      const rel = relPath(file);
      if (!rel.startsWith("views/project/")) {
        continue;
      }
      const template = templateOf(file, readSource(file));
      for (const segment of template.split("<")) {
        const match = /^([A-Z]\w*)\b/.exec(segment);
        if (match && !MULTI_SCOPE_COMPONENTS.has(match[1]!) && /\s:project-id\s*=/.test(segment)) {
          violations.push(`${rel} → <${match[1]} :project-id>`);
        }
      }
    }
    expect(violations, `当前项目 id 经门面自取，宿主不得透传：\n${violations.join("\n")}`).toEqual([]);
  });

  it("domain layer imports no Vue runtime or icon packages", () => {
    const violations: string[] = [];

    for (const file of files) {
      const importer = relPath(file);
      if (!importer.startsWith("domain/")) {
        continue;
      }
      const { code, lineOffset } = scriptOf(file, readSource(file));
      if (!code.trim()) {
        continue;
      }
      for (const imported of forbiddenPackageImports(code)) {
        violations.push(`${importer}:${imported.line + lineOffset} → ${imported.path}`);
      }
    }

    expect(
      violations,
      `禁止 domain 直接依赖 Vue 运行时或图标包（图标资源走 shared/components/enum/icons）：\n${violations.join("\n")}`,
    ).toEqual([]);
  });
});
