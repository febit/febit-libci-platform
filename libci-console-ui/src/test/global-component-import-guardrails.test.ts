/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: `.vue` templates resolve components through the plugin registry, but a `.ts` render helper that calls
// `h(SomeComponent)` binds the name lexically — relying on the global registry makes the dependency invisible to the
// import graph, so it survives refactors that delete or move the component.
import { readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";

import { eachNode, parseScript, readSource, relPath, SRC, walkSource } from "./scan";

const GLOBAL_COMPONENTS = new Set(
  [...readFileSync(join(SRC, "components.d.ts"), "utf8").matchAll(/^\s+(\w+): typeof import\(['"]\.\//gm)].map(
    match => match[1]!,
  ),
);

interface ScriptNode {
  type: string;
  loc?: { start: { line: number } };
  callee?: { type: string; name?: string };
  arguments?: Array<{ type: string; name?: string }>;
  specifiers?: Array<{ local?: { name?: string } }>;
}

function identifiersOf(code: string): { imported: Set<string>; rendered: Array<{ name: string; line: number }> } {
  const imported = new Set<string>();
  const rendered: Array<{ name: string; line: number }> = [];
  eachNode(parseScript(code), node => {
    const current = node as unknown as ScriptNode;
    if (current.type === "ImportDeclaration") {
      for (const specifier of current.specifiers ?? []) {
        if (specifier.local?.name) {
          imported.add(specifier.local.name);
        }
      }
    }
    const first = current.arguments?.[0];
    if (current.type === "CallExpression" && current.callee?.name === "h" && first?.type === "Identifier") {
      rendered.push({ name: first.name!, line: current.loc?.start.line ?? 0 });
    }
  });
  return { imported, rendered };
}

describe("global component implicit dependency guardrails", () => {
  const files = walkSource({ include: /\.ts$/ });

  it("scan reads global component list", () => {
    expect(GLOBAL_COMPONENTS.size).toBeGreaterThan(50);
    expect(GLOBAL_COMPONENTS.has("EnumDisplay")).toBe(true);
  });

  it(".ts renderers explicitly import h() components", () => {
    const violations: string[] = [];
    for (const file of files) {
      const { imported, rendered } = identifiersOf(readSource(file));
      for (const item of rendered) {
        if (GLOBAL_COMPONENTS.has(item.name) && !imported.has(item.name)) {
          violations.push(`${relPath(file)}:${item.line} → h(${item.name})`);
        }
      }
    }
    expect(violations, `全局组件在 .ts 中隐式引用：\n${violations.join("\n")}`).toEqual([]);
  });
});
