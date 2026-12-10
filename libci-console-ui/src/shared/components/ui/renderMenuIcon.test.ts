/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { VNode } from "vue";
import { h } from "vue";
import { NIcon } from "naive-ui";
import { describe, expect, it } from "vitest";

import { renderMenuIcon } from "@/shared/components/ui/renderMenuIcon";

const Dummy = { name: "Dummy", render: () => h("span") };

describe("renderMenuIcon", () => {
  it("returns a renderer producing an NIcon that wraps the icon", () => {
    const renderer = renderMenuIcon(Dummy, 20);
    const vnode = renderer();
    expect(vnode.type).toBe(NIcon);
    expect((vnode.props as { size: number }).size).toBe(20);
    const inner = (vnode.children as { default: () => VNode }).default();
    expect(inner.type).toBe(Dummy);
  });

  it("defaults the icon size to 18", () => {
    const vnode = renderMenuIcon(Dummy)();
    expect((vnode.props as { size: number }).size).toBe(18);
  });
});
