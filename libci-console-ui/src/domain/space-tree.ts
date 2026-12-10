/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Visibility } from "@/api/schema";

export type SpaceNode<T> = T & { children?: SpaceNode<T>[] };

export interface SpaceTreeFields {
  id: number;
  parentId?: number | null;
  name?: string | null;
  fullPath?: string | null;
  visibility?: Visibility | string | null;
}

export function buildSpaceTree<T extends { id: number; parentId?: number | null }>(list: readonly T[]): SpaceNode<T>[] {
  const map = new Map<number, SpaceNode<T>>();
  for (const n of list) {
    map.set(n.id, { ...n });
  }
  const roots: SpaceNode<T>[] = [];
  for (const n of list) {
    const node = map.get(n.id);
    if (!node) {
      continue;
    }
    const parentId = n.parentId ?? null;
    if (parentId == null || !map.has(parentId)) {
      roots.push(node);
    } else {
      const parent = map.get(parentId);
      if (!parent) {
        continue;
      }
      (parent.children ??= []).push(node);
    }
  }
  return roots;
}

export function matchSpaceNode(n: SpaceTreeFields, q: string, visibilities: readonly Visibility[] = []): boolean {
  if (q && !`${n.name ?? ""} ${n.fullPath ?? ""}`.toLowerCase().includes(q.toLowerCase())) {
    return false;
  }
  if (visibilities.length && !visibilities.includes(n.visibility as Visibility)) {
    return false;
  }
  return true;
}

export function filterSpaceTree<T extends SpaceTreeFields>(
  nodes: readonly SpaceNode<T>[],
  q: string,
  visibilities: readonly Visibility[],
): SpaceNode<T>[] {
  const out: SpaceNode<T>[] = [];
  for (const n of nodes) {
    const kids = n.children ? filterSpaceTree(n.children, q, visibilities) : [];
    if (matchSpaceNode(n, q, visibilities) || kids.length) {
      out.push(kids.length ? { ...n, children: kids } : n);
    }
  }
  return out;
}

export function buildAndFilterSpaceTree<T extends SpaceTreeFields>(
  list: readonly T[],
  q: string,
  visibilities: readonly Visibility[],
): SpaceNode<T>[] {
  return filterSpaceTree(buildSpaceTree(list), q, visibilities);
}
