/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { existsSync, readdirSync, readFileSync, realpathSync, writeFileSync } from "node:fs";
import { dirname, join, relative, resolve, sep } from "node:path";
import process from "node:process";
import { fileURLToPath } from "node:url";

export const SCRIPTS_DIR = dirname(fileURLToPath(import.meta.url));
export const ROOT_DIR = resolve(SCRIPTS_DIR, "..");
export const REPO_ROOT = resolve(SCRIPTS_DIR, "..", "..");
export const SRC_DIR = join(ROOT_DIR, "src");

export const DEFAULT_SKIP_DIRS = new Set(["node_modules", "dist", "coverage", ".git"]);

export const LICENSE_HEADER_BLOCK = `/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
`;

export const LICENSE_HEADER_VUE = `<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
`;

export function readText(file) {
  return readFileSync(file, "utf8");
}

export function writeText(file, text) {
  writeFileSync(file, text);
}

export function relTo(base, p) {
  return relative(base, p).split(sep).join("/");
}

export function readLines(file) {
  return readText(file).split("\n");
}

/** Returns an empty array when unreadable (e.g. missing). */
export function readDir(dir) {
  try {
    return readdirSync(dir, { withFileTypes: true });
  } catch {
    return [];
  }
}

/**
 * @param {string} dir
 * @param {{ skipDirs?: Set<string>, match?: (path: string, name: string) => boolean }} [options]
 * @param {string[]} [out]
 * @returns {string[]} Absolute paths of the matching files.
 */
export function walkFiles(dir, { skipDirs = DEFAULT_SKIP_DIRS, match = () => true } = {}, out = []) {
  if (!existsSync(dir)) {
    throw new Error(`walkFiles: scan root does not exist: ${dir}`);
  }
  for (const entry of readDir(dir)) {
    const full = join(dir, entry.name);
    if (entry.isDirectory()) {
      if (!skipDirs.has(entry.name)) {
        walkFiles(full, { skipDirs, match }, out);
      }
    } else if (match(full, entry.name)) {
      out.push(full);
    }
  }
  return out;
}

export function parseArgs(argv = process.argv.slice(2)) {
  const values = new Map();
  const flags = new Set();
  for (const arg of argv) {
    const m = /^--([^=]+)=(.*)$/.exec(arg);
    if (m) {
      values.set(m[1], m[2]);
    } else if (arg.startsWith("--")) {
      flags.add(arg.slice(2));
    }
  }
  return {
    has: name => flags.has(name),
    get: (name, fallback = null) => (values.has(name) ? values.get(name) : fallback),
  };
}

export function isMain(metaUrl) {
  const entry = process.argv[1];
  return entry != null && realpathSync(entry) === fileURLToPath(metaUrl);
}

export function banner(title) {
  console.log("=".repeat(72));
  console.log(` ${title}`);
  console.log("=".repeat(72));
}
