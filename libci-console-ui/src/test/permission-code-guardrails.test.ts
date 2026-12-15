/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: permission code literals may only appear in the flattened tables — a scattered mistyped literal
// raises no error and silently breaks authorization checks.
import { describe, expect, it } from "vitest";

import { PERMISSION_CATALOG } from "@/devkit/permissionCatalog";
import { AdminScope } from "@/domain/admin-scopes";
import { ProjScope } from "@/domain/project-scopes";
import type { AstNode } from "./scan";
import { eachNode, parseScript, readSource, relPath, scriptOf, templateOf, walkSource } from "./scan";

// "Flattened tables" where permission code literals may appear.
const ALLOWED = new Set(["domain/admin-scopes.ts", "domain/project-scopes.ts", "devkit/permissionCatalog.ts"]);

// The whole string is a permission code (namespace + at least one `:`-separated lowercase segment, `_` / `-` ok).
const PREFIX = "(?:admin|perm:libci|project:this)";
const CODE_SHAPE = new RegExp(`^${PREFIX}:[a-z0-9_-]+(?::[a-z0-9_-]+)*$`);

const TPL_DOUBLE = new RegExp(`\\b(?:can|v-can)="(${PREFIX}:[a-z0-9_-]+(?::[a-z0-9_-]+)*)"`, "g");
const TPL_SINGLE = new RegExp(`\\b:can='(${PREFIX}:[a-z0-9_-]+(?::[a-z0-9_-]+)*)'`, "g");

function collectTemplateCodes(tmpl: string, rel: string): Hit[] {
  const hits: Hit[] = [];
  for (const re of [TPL_DOUBLE, TPL_SINGLE]) {
    re.lastIndex = 0;
    for (let m = re.exec(tmpl); m !== null; m = re.exec(tmpl)) {
      const code = m[1]!;
      const line = tmpl.slice(0, m.index).split("\n").length;
      hits.push({ file: rel, at: `${rel}:${line}`, detail: `"${code}"` });
    }
  }
  return hits;
}

interface Hit {
  file: string;
  at: string;
  detail: string;
}

interface ScanResult {
  scanned: number;
  builderCalls: Hit[];
  rawCodes: Hit[];
  templateCodes: Hit[];
}

function scan(): ScanResult {
  const files = walkSource({ include: /\.(?:ts|vue)$/ });
  const builderCalls: Hit[] = [];
  const rawCodes: Hit[] = [];
  const templateCodes: Hit[] = [];

  for (const file of files) {
    const raw = readSource(file);
    const rel = relPath(file);
    const { code, lineOffset } = scriptOf(file, raw);
    templateCodes.push(...collectTemplateCodes(templateOf(file, raw), rel));
    if (!code) {
      continue;
    }
    const ast = parseScript(code);
    const at = (node: AstNode) => `${rel}:${node.loc.start.line + lineOffset}`;

    eachNode(ast.program, node => {
      const callee = node.type === "CallExpression" ? node.callee : undefined;
      if (callee?.type === "Identifier" && (callee.name === "memberCode" || callee.name === "adminCode")) {
        const arg = node.arguments?.[0];
        if (arg?.type === "StringLiteral" && typeof arg.value === "string") {
          builderCalls.push({ file: rel, at: at(node), detail: `${callee.name}("${arg.value}")` });
        }
      }
      if (node.type === "StringLiteral" && typeof node.value === "string" && CODE_SHAPE.test(node.value)) {
        rawCodes.push({ file: rel, at: at(node), detail: `"${node.value}"` });
      }
    });
  }
  return {
    scanned: files.length,
    builderCalls,
    rawCodes,
    templateCodes,
  };
}

const RAW_HIGHER_DECISION = /\|\|\s*t\(["']base\.action\.higherPermission\.tooltip["']\)/g;

function scanHigherDecisions(): { raw: string[]; callSites: number } {
  const raw: string[] = [];
  let callSites = 0;
  for (const file of walkSource({ include: /\.(?:ts|vue)$/ })) {
    const source = readSource(file);
    const rel = relPath(file);
    for (const match of source.matchAll(RAW_HIGHER_DECISION)) {
      const line = source.slice(0, match.index ?? 0).split("\n").length;
      raw.push(`${rel}:${line}`);
    }
    if (!rel.endsWith(".test.ts") && rel !== "domain/permission.ts") {
      callSites += source.match(/\bhigherPermissionDecision\(/g)?.length ?? 0;
    }
  }
  return { raw, callSites };
}

describe("permission code literal guardrails", () => {
  const result = scan();

  it("memberCode / adminCode literals only in flattened tables", () => {
    const stray = result.builderCalls.filter(h => !ALLOWED.has(h.file)).map(h => `${h.at} → ${h.detail}`);
    expect(stray, `权限码字面量应集中在铺平表（${[...ALLOWED].join(", ")}）：\n${stray.join("\n")}`).toEqual([]);
  });

  it("bare permission code literals only in flattened tables", () => {
    const stray = result.rawCodes.filter(h => !ALLOWED.has(h.file)).map(h => `${h.at} → ${h.detail}`);
    expect(stray, `权限码应走常量表，勿在业务代码里裸拼：\n${stray.join("\n")}`).toEqual([]);
  });

  it("template permission code literals only in flattened tables", () => {
    const stray = result.templateCodes.filter(h => !ALLOWED.has(h.file)).map(h => `${h.at} → ${h.detail}`);
    expect(stray, `模板应引用 AdminScope/ProjScope 常量，勿裸写权限码：\n${stray.join("\n")}`).toEqual([]);
  });

  it("scan covers repo and flattened tables", () => {
    expect(result.scanned).toBeGreaterThan(100);
    const inTables = result.builderCalls.filter(h => ALLOWED.has(h.file));
    expect(inTables.length).toBeGreaterThan(10);
    expect(CODE_SHAPE.test("admin:git-instances:create")).toBe(true);
    expect(CODE_SHAPE.test("perm:libci:any:maintenance")).toBe(true);
    expect(CODE_SHAPE.test("project:this:projects:view")).toBe(true);
    expect(CODE_SHAPE.test("user@example.com")).toBe(false);
    expect(CODE_SHAPE.test("admin:")).toBe(false);
  });
});

describe("permission code table alignment", () => {
  it("every projScope value is in PERMISSION_CATALOG", () => {
    const catalog = new Set<string>(PERMISSION_CATALOG);
    const missing = Object.entries(ProjScope)
      .filter(([, code]) => !catalog.has(code))
      .map(([name, code]) => `${name} (${code})`);
    expect(missing, `ProjScope 有项未登记到 PERMISSION_CATALOG：\n${missing.join("\n")}`).toEqual([]);
  });

  it("adminScope values are non-empty, namespaced and unique", () => {
    const entries = Object.entries(AdminScope);
    for (const [, code] of entries) {
      expect(typeof code).toBe("string");
      expect(code.length).toBeGreaterThan(0);
      expect(code.startsWith("admin:") || code.startsWith("perm:")).toBe(true);
    }
    const values = entries.map(([, code]) => code);
    expect(new Set(values).size).toBe(values.length);

    const catalog = new Set<string>(PERMISSION_CATALOG);
    const missing = Object.entries(AdminScope)
      .filter(([, code]) => String(code).startsWith("perm:") && !catalog.has(String(code)))
      .map(([name, code]) => `${name} (${code})`);
    expect(missing, `AdminScope 的 perm: 码未登记到 PERMISSION_CATALOG：\n${missing.join("\n")}`).toEqual([]);
  });
});

describe("permission decision guardrails", () => {
  const result = scanHigherDecisions();

  it("higher-permission hints use higherPermissionDecision", () => {
    expect(result.raw, `裸写 can() || 提示会让隐藏 / 禁用语义漂移：\n${result.raw.join("\n")}`).toEqual([]);
  });

  it("scan detects factory call sites", () => {
    expect(result.callSites).toBeGreaterThan(0);
  });
});
