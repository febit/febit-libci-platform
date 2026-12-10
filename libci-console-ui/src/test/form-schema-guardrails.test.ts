/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: validateAll walks the whole schema, so a rule on a field absent from defaultValues makes
// validation.valid permanently false and submit() silently returns without any API call.
import { describe, expect, it } from "vitest";

import type { AstNode } from "./scan";
import { eachNode, isNode, parseScript, readSource, relPath, scriptOf, walkSource } from "./scan";

// The node attached to an ObjectProperty's `value` field (no node when it is a literal text).
function valueNode(node: AstNode | undefined): AstNode | undefined {
  return isNode(node?.value) ? node.value : undefined;
}

// Strip `as X` / `satisfies X` wrappers (babel emits no parenthesis nodes) to reveal the object literal.
function unwrap(node: AstNode | undefined): AstNode | undefined {
  let cur = node;
  while (cur && (cur.type === "TSAsExpression" || cur.type === "TSSatisfiesExpression")) {
    cur = cur.expression;
  }
  return cur;
}

// Top-level keys of an object literal; an unresolvable `...spread` is marked `...`.
function literalKeys(node: AstNode | undefined): string[] | undefined {
  if (!node || node.type !== "ObjectExpression") {
    return undefined;
  }
  const keys: string[] = [];
  for (const prop of node.properties ?? []) {
    if (prop.type === "SpreadElement") {
      keys.push("...");
    } else if (prop.type === "ObjectProperty" || prop.type === "ObjectMethod") {
      const name = prop.key;
      if (name?.type === "Identifier" && typeof name.name === "string") {
        keys.push(name.name);
      } else if (name?.type === "StringLiteral" && typeof name.value === "string") {
        keys.push(name.value);
      }
    }
  }
  return keys;
}

function returnedKeys(body: AstNode | undefined): string[] | undefined {
  let found: string[] | undefined;
  eachNode(body, node => {
    if (!found && node.type === "ReturnStatement") {
      found = literalKeys(unwrap(node.argument));
    }
  });
  return found;
}

// Data keys: object literal / function returning one / identifier pointing at a same-file declaration.
function dataKeys(node: AstNode | undefined, root: unknown): string[] | undefined {
  const expr = unwrap(node);
  if (!expr) {
    return undefined;
  }
  const direct = literalKeys(expr);
  if (direct) {
    return direct;
  }
  if (expr.type === "ArrowFunctionExpression" || expr.type === "FunctionExpression") {
    const body = unwrap(expr.body);
    return body && body.type === "ObjectExpression" ? literalKeys(body) : returnedKeys(expr.body);
  }
  if (expr.type === "CallExpression") {
    for (const arg of expr.arguments ?? []) {
      const inner = dataKeys(arg, root);
      if (inner) {
        return inner;
      }
    }
    return undefined;
  }
  if (expr.type === "Identifier" && typeof expr.name === "string") {
    const name = expr.name;
    let found: string[] | undefined;
    eachNode(root, n => {
      if (found) {
        return;
      }
      const declared = n.id?.type === "Identifier" ? n.id.name : undefined;
      if (declared !== name) {
        return;
      }
      if (n.type === "VariableDeclarator") {
        found = dataKeys(n.init, root);
      } else if (n.type === "FunctionDeclaration") {
        found = returnedKeys(n.body);
      }
    });
    return found;
  }
  return undefined;
}

// Rule keys: literal / `computed(() => ({ ... }))` / immediately-invoked function.
function ruleKeys(node: AstNode | undefined): string[] | undefined {
  const expr = unwrap(node);
  if (!expr) {
    return undefined;
  }
  const direct = literalKeys(expr);
  if (direct) {
    return direct;
  }
  if (expr.type === "ArrowFunctionExpression") {
    return literalKeys(unwrap(expr.body));
  }
  if (expr.type === "CallExpression") {
    for (const arg of expr.arguments ?? []) {
      const inner = ruleKeys(arg);
      if (inner) {
        return inner;
      }
    }
  }
  return undefined;
}

interface RuleSet {
  at: string;
  label: string;
  rules: string[];
  /** Data keys at this call site; undefined when unresolvable (that call site is not asserted). */
  data: string[] | undefined;
}

function collectRuleSets(): RuleSet[] {
  const files = walkSource({ include: /\.(?:ts|vue)$/ });
  const out: RuleSet[] = [];

  for (const file of files) {
    const raw = readSource(file);
    const { code, lineOffset } = scriptOf(file, raw);
    if (!code) {
      continue;
    }
    const ast = parseScript(code);
    const rel = relPath(file);

    eachNode(ast.program, node => {
      if (node.type !== "CallExpression" || node.callee?.type !== "Identifier" || node.callee.name !== "useFormModel") {
        return;
      }
      const options = unwrap(node.arguments?.[0]);
      if (!options || options.type !== "ObjectExpression") {
        return;
      }
      let data: string[] | undefined;
      const ruleSets: Array<{ label: string; rules: string[] | undefined }> = [];
      for (const prop of options.properties ?? []) {
        const label = prop.key?.type === "Identifier" ? prop.key.name : undefined;
        if (prop.type !== "ObjectProperty" || typeof label !== "string") {
          continue;
        }
        if (label === "defaultValues") {
          data = dataKeys(valueNode(prop), ast.program);
        } else if (label === "schema") {
          ruleSets.push({ label, rules: ruleKeys(valueNode(prop)) });
        } else if (label === "validators") {
          const triggers = unwrap(valueNode(prop));
          if (triggers?.type === "ObjectExpression") {
            for (const trigger of triggers.properties ?? []) {
              const triggerLabel = trigger.key?.type === "Identifier" ? trigger.key.name : undefined;
              if (trigger.type === "ObjectProperty" && typeof triggerLabel === "string") {
                ruleSets.push({ label: `validators.${triggerLabel}`, rules: ruleKeys(valueNode(trigger)) });
              }
            }
          }
        }
      }
      const line = node.loc.start.line + lineOffset;
      for (const set of ruleSets) {
        if (set.rules) {
          out.push({ at: `${rel}:${line}`, label: set.label, rules: set.rules, data });
        }
      }
    });
  }
  return out;
}

describe("useFormModel schema 护栏", () => {
  const ruleSets = collectRuleSets();

  it("静态可解析的 schema 键都来自数据（不存在的字段 = 恒假校验 = 静默阻断提交）", () => {
    const violations: string[] = [];
    for (const set of ruleSets) {
      if (!set.data) {
        continue;
      }
      const known = new Set([...set.data, "..."]);
      const phantom = set.rules.filter(key => !known.has(key));
      if (phantom.length) {
        violations.push(`${set.at} [${set.label}] → ${phantom.join(", ")}`);
      }
    }
    expect(
      violations,
      `schema / validators 声明了数据里不存在的字段；它会让 validation.valid 恒假、useFormAction.submit 静默 return false：\n${violations.join("\n")}`,
    ).toEqual([]);
  });

  it("解析覆盖率自检：解析器仍能定位 useFormModel 调用点与数据键（防静默失效）", () => {
    expect(ruleSets.length).toBeGreaterThan(0);
    expect(ruleSets.some(set => set.data != null)).toBe(true);
  });
});
