/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */

/** Keys holding `undefined` count as absent: normalization must not read as a change, or autosave overwrites the draft. */
export function deepEqual(a: unknown, b: unknown): boolean {
  if (a === b) {
    return true;
  }
  if (a == null || b == null) {
    return a === b;
  }
  if (typeof a !== "object" || typeof b !== "object") {
    return false;
  }
  if (Array.isArray(a) || Array.isArray(b)) {
    if (!Array.isArray(a) || !Array.isArray(b) || a.length !== b.length) {
      return false;
    }
    return a.every((item, index) => deepEqual(item, b[index]));
  }
  const left = a as Record<string, unknown>;
  const right = b as Record<string, unknown>;
  const keys = Object.keys(left).filter(key => left[key] !== undefined);
  const otherKeys = Object.keys(right).filter(key => right[key] !== undefined);
  if (keys.length !== otherKeys.length) {
    return false;
  }
  return keys.every(key => right[key] !== undefined && deepEqual(left[key], right[key]));
}

export function clone<T>(value: T): T {
  if (value == null || typeof value !== "object") {
    return value;
  }
  try {
    return structuredClone(value);
  } catch {
    return JSON.parse(JSON.stringify(value)) as T;
  }
}

export function valueAtPath(root: unknown, path: string): unknown {
  if (root != null && typeof root === "object" && path in (root as Record<string, unknown>)) {
    return (root as Record<string, unknown>)[path];
  }
  let current = root;
  for (const part of path.split(".")) {
    if (current == null || typeof current !== "object") {
      return undefined;
    }
    current = (current as Record<string, unknown>)[part];
  }
  return current;
}

export function setAtPath(root: Record<string, unknown>, path: string, value: unknown): void {
  if (path in root) {
    root[path] = value;
    return;
  }
  const parts = path.split(".");
  let node = root;
  for (const part of parts.slice(0, -1)) {
    const next = node[part];
    if (next == null || typeof next !== "object") {
      return;
    }
    node = next as Record<string, unknown>;
  }
  const leaf = parts.at(-1);
  if (leaf) {
    node[leaf] = value;
  }
}
