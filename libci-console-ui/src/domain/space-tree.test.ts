/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Visibility } from "@/api/schema";
import { describe, expect, it } from "vitest";

import { buildAndFilterSpaceTree, buildSpaceTree } from "./space-tree";

interface Sample {
  id: number;
  parentId?: number | null;
  name?: string | null;
  fullPath?: string | null;
  visibility?: Visibility | string | null;
}

function sample(): Sample[] {
  return [
    { id: 1, parentId: null, name: "root", fullPath: "root", visibility: "INTERNAL" },
    { id: 2, parentId: 1, name: "child", fullPath: "root/child", visibility: "PRIVATE" },
    { id: 3, parentId: 1, name: "other", fullPath: "root/other", visibility: "PUBLIC" },
    { id: 4, parentId: 2, name: "leaf", fullPath: "root/child/leaf", visibility: "PRIVATE" },
    { id: 5, parentId: null, name: "lonely", fullPath: "lonely", visibility: "INTERNAL" },
  ];
}

describe("space-tree", () => {
  it("builds hierarchy by parentId", () => {
    const roots = buildSpaceTree(sample());
    expect(roots).toHaveLength(2);
    expect(roots[0]?.id).toBe(1);
    expect(roots[0]?.children).toHaveLength(2);
    expect(roots[0]?.children?.[0]?.id).toBe(2);
    expect(roots[0]?.children?.[0]?.children?.[0]?.id).toBe(4);
  });

  it("treats missing parent as root", () => {
    const roots = buildSpaceTree([{ id: 9, parentId: 99, name: "orphan" }]);
    expect(roots).toHaveLength(1);
    expect(roots[0]?.id).toBe(9);
  });

  it("keeps ancestors of a matched leaf", () => {
    const tree = buildAndFilterSpaceTree(sample(), "leaf", []);
    expect(tree).toHaveLength(1);
    expect(tree[0]?.id).toBe(1);
    expect(tree[0]?.children?.[0]?.id).toBe(2);
    expect(tree[0]?.children?.[0]?.children?.[0]?.id).toBe(4);
  });

  it("does not collapse when node matches but has no children", () => {
    const tree = buildAndFilterSpaceTree(sample(), "other", []);
    expect(tree).toHaveLength(1);
    expect(tree[0]?.id).toBe(1);
    expect(tree[0]?.children?.[0]?.id).toBe(3);
  });

  it("filters by visibility multi-select, keeping the ancestor chain", () => {
    const vis: Visibility[] = ["PUBLIC"];
    const tree = buildAndFilterSpaceTree(sample(), "", vis);
    expect(tree).toHaveLength(1);
    expect(tree[0]?.id).toBe(1);
    expect(tree[0]?.children?.[0]?.id).toBe(3);
  });
});
