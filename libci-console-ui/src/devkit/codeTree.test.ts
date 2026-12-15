/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { CodeNode } from "./codeTree";
import { buildPermissionTree } from "./codeTree";
import { describe, expect, it } from "vitest";

function find(nodes: CodeNode[], seg: string): CodeNode | undefined {
  return nodes.find(n => n.segment === seg);
}

describe("buildPermissionTree", () => {
  it("splits by colon, sorts segments alphabetically", () => {
    const tree = buildPermissionTree(["a:b:c", "a:x", "z"], []);
    expect(tree.map(n => n.segment)).toEqual(["a", "z"]);
    const a = find(tree, "a")!;
    expect(a.children.map(n => n.segment)).toEqual(["b", "x"]);
  });

  it("last segment is leaf, path is full code, leaves is itself", () => {
    const tree = buildPermissionTree(["a:b:c"], []);
    const c = find(find(tree, "a")!.children, "b")!.children[0]!;
    expect(c.segment).toBe("c");
    expect(c.isLeaf).toBe(true);
    expect(c.path).toBe("a:b:c");
    expect(c.leaves).toEqual(["a:b:c"]);
  });

  it("prefix node is not leaf, leaves aggregates all descendant leaf paths", () => {
    const tree = buildPermissionTree(["a:b:c", "a:b:d", "a:x"], []);
    const a = find(tree, "a")!;
    expect(a.isLeaf).toBe(false);
    // Inner nodes need their own expand key; an empty one made every branch toggle together.
    expect(a.path).toBe("a");
    expect(a.leaves.sort()).toEqual(["a:b:c", "a:b:d", "a:x"]);

    const b = find(a.children, "b")!;
    expect(b.isLeaf).toBe(false);
    expect(b.path).toBe("a:b");
    expect(b.path).not.toBe(a.path);
    expect(b.leaves.sort()).toEqual(["a:b:c", "a:b:d"]);
  });

  it("codes in owned but not catalog also appear as leaves", () => {
    const tree = buildPermissionTree([], ["solo"]);
    const solo = find(tree, "solo")!;
    expect(solo.isLeaf).toBe(true);
    expect(solo.path).toBe("solo");
    const tree2 = buildPermissionTree([], ["external:only"]);
    const ext = find(tree2, "external")!;
    expect(ext.isLeaf).toBe(false);
    expect(find(ext.children, "only")!.path).toBe("external:only");
    const tree3 = buildPermissionTree(["a:b:c"], ["a:b:c"]);
    expect(find(find(tree3, "a")!.children, "b")!.children).toHaveLength(1);
  });

  it("empty catalog and owned return empty tree", () => {
    expect(buildPermissionTree([], [])).toEqual([]);
  });
});
