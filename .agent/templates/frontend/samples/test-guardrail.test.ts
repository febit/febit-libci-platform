// @vitest-environment node
/** Guardrail test skeleton; replace RULE_RE with the repository rule being enforced. */
import { readdirSync, readFileSync, statSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";

const SRC = join(import.meta.dirname, "..");

function walk(dir: string, acc: string[]): void {
  for (const entry of readdirSync(dir)) {
    const full = join(dir, entry);
    if (statSync(full).isDirectory()) {
      if (entry === "node_modules" || entry === "dist" || entry === ".git") {
        continue;
      }
      walk(full, acc);
    } else if (/\.(?:ts|vue)$/.test(entry) && !/\.(?:test|spec)\.(?:ts|vue)$/.test(entry)) {
      acc.push(full);
    }
  }
}

// TODO: replace with the real red-line regexes used by the repository guardrails.
const RULE_RE = /NAlert/g;

describe("Xxx 红线护栏", () => {
  const files: string[] = [];
  walk(SRC, files);

  const violations = files.flatMap(file => {
    const raw = readFileSync(file, "utf8");
    const rel = file.slice(SRC.length + 1);
    return [...raw.matchAll(RULE_RE)].map(match => {
      const index = match.index ?? 0;
      return `${rel}:${raw.slice(0, index).split("\n").length}`;
    });
  });

  it("源码中零触发红线模式", () => {
    expect(violations, `以下位置命中红线（需消除）：\n${violations.join("\n")}`).toEqual([]);
  });

  it("覆盖率自检：扫描器仍覆盖足量文件（防静默失效）", () => {
    expect(files.length).toBeGreaterThan(50);
  });
});
