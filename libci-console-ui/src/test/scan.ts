/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { readdirSync, readFileSync, statSync } from "node:fs";
import { join } from "node:path";
import { babelParse, parse as parseSfc } from "vue/compiler-sfc";

export const SRC = join(import.meta.dirname, "..");

export interface WalkOptions {
  /** File extensions to include, e.g. /\.(?:ts|vue)$/ or /\.(?:css|vue)$/. */
  include: RegExp;
  /** Include test files (and the test directory), which source scans normally skip. */
  tests?: boolean;
}

const SKIP_DIRS = new Set(["node_modules", "dist", ".git"]);
const SKIP_TESTS = /\.(?:test|spec)\.(?:ts|vue)$/;
const SKIP_DTS = /\.d\.ts$/;
const TEST_DIR = join(SRC, "test");

export function walkSource(options: WalkOptions): string[] {
  const acc: string[] = [];
  const walk = (dir: string): void => {
    for (const entry of readdirSync(dir)) {
      const full = join(dir, entry);
      if (statSync(full).isDirectory()) {
        if (!SKIP_DIRS.has(entry) && (options.tests || full !== TEST_DIR)) {
          walk(full);
        }
        continue;
      }
      if (!options.include.test(entry) || SKIP_DTS.test(entry) || (!options.tests && SKIP_TESTS.test(entry))) {
        continue;
      }
      acc.push(full);
    }
  };
  walk(SRC);
  return acc;
}

export function relPath(file: string): string {
  return file.slice(SRC.length + 1);
}

export function readSource(file: string): string {
  return readFileSync(file, "utf8");
}

// SFC parser, not a regex: attribute values such as `generic="T = Record<string, unknown>"` contain `>`.
export function scriptOf(file: string, raw: string): { code: string; lineOffset: number } {
  if (!file.endsWith(".vue")) {
    return { code: raw, lineOffset: 0 };
  }
  const { descriptor } = parseSfc(raw, { filename: file });
  const block = descriptor.scriptSetup ?? descriptor.script;
  if (!block) {
    return { code: "", lineOffset: 0 };
  }
  return { code: block.content, lineOffset: block.loc.start.line - 1 };
}

export function templateOf(file: string, raw: string): string {
  if (!file.endsWith(".vue")) {
    return "";
  }
  const { descriptor } = parseSfc(raw, { filename: file });
  return descriptor.template?.content ?? "";
}

// Narrow model of the Babel AST.
export interface AstNode {
  type: string;
  loc: { start: { line: number } };
  name?: string;
  value?: unknown;
  key?: AstNode;
  id?: AstNode;
  init?: AstNode;
  callee?: AstNode;
  object?: AstNode;
  property?: AstNode;
  arguments?: AstNode[];
  properties?: AstNode[];
  expression?: AstNode;
  argument?: AstNode;
  body?: AstNode;
}

export function isNode(value: unknown): value is AstNode {
  return typeof value === "object" && value !== null && "type" in value && typeof value.type === "string";
}

export function eachNode(root: unknown, visit: (node: AstNode) => void): void {
  if (Array.isArray(root)) {
    for (const item of root) {
      eachNode(item, visit);
    }
    return;
  }
  if (!isNode(root)) {
    return;
  }
  visit(root);
  for (const value of Object.values(root)) {
    eachNode(value, visit);
  }
}

// TS 7 (native) typescript main entry exports only version: parse via babelParse re-exported by vue/compiler-sfc.
export function parseScript(code: string) {
  return babelParse(code, { sourceType: "module", plugins: ["typescript"] });
}
