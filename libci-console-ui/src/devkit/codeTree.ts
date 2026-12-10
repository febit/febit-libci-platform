/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { createInjectionState } from "@vueuse/core";

export interface CodeNode {
  segment: string;
  path: string;
  isLeaf: boolean;
  leaves: string[];
  children: CodeNode[];
}

export interface DevkitPermApi {
  isOwned: (code: string) => boolean;
  isOriginallyOwned: (code: string) => boolean;
  grant: (code: string) => void;
  revoke: (code: string) => void;
  setMany: (codes: string[], on: boolean) => void;
  isExpanded: (path: string) => boolean;
  toggleExpand: (path: string) => void;
}

export const [provideDevkitPerm, useDevkitPerm] = createInjectionState((api: DevkitPermApi) => api);

interface RawNode {
  children: Record<string, RawNode>;
  /** Expand key: the accumulated prefix for inner nodes, the full code for leaves. */
  path: string | null;
  /** Permission code; only leaves carry one. */
  code: string | null;
}

function insert(root: Record<string, RawNode>, parts: string[], path: string): void {
  let cur = root;
  let acc = "";
  for (let i = 0; i < parts.length; i++) {
    const part = parts[i];
    if (part === undefined) {
      continue;
    }
    acc = acc ? `${acc}:${part}` : part;
    if (!cur[part]) {
      cur[part] = { children: {}, path: acc, code: null };
    }
    if (i === parts.length - 1) {
      cur[part].path = path;
      cur[part].code = path;
    }
    cur = cur[part].children;
  }
}

function toNodes(map: Record<string, RawNode>): CodeNode[] {
  return Object.entries(map)
    .sort(([a], [b]) => a.localeCompare(b))
    .map(([seg, entry]) => {
      const children = toNodes(entry.children);
      const leaves = (entry.code ? [entry.code] : []).concat(children.flatMap(c => c.leaves));
      return {
        segment: seg,
        path: entry.path ?? seg,
        isLeaf: entry.code != null && children.length === 0,
        leaves,
        children,
      };
    });
}

export function buildPermissionTree(catalog: string[], owned: string[]): CodeNode[] {
  const root: Record<string, RawNode> = {};
  for (const code of [...catalog, ...owned]) {
    insert(root, code.split(":"), code);
  }
  return toNodes(root);
}
