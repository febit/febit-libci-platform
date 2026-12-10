/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import { renderAvatar } from "@/components/business/renderAvatar";

function propsOf(vnode: ReturnType<typeof renderAvatar>): Record<string, unknown> {
  return vnode.props as Record<string, unknown>;
}

describe("renderAvatar", () => {
  it("无版本无外部 URL：产出 AvatarView 且不携版本/图片，回退字母色块", () => {
    const vnode = renderAvatar({ name: " John Doe ", size: 32 });
    expect(vnode.type).toBe(AvatarView);
    const props = propsOf(vnode);
    expect(props.name).toBe(" John Doe ");
    expect(props.size).toBe(32);
    expect(props.round).toBe(false);
    expect(props.kind).toBeUndefined();
    expect(props.avatar).toBeUndefined();
  });

  it("外部显式 avatar：直连 URL 透传给 AvatarView，round 时不传 radius", () => {
    const vnode = renderAvatar({ name: "X", avatar: "http://x/y.png", round: true, size: 40 });
    const props = propsOf(vnode);
    expect(vnode.type).toBe(AvatarView);
    expect(props.avatar).toBe("http://x/y.png");
    expect(props.round).toBe(true);
    expect(props.radius).toBeUndefined();
  });

  it("版本化 avatarRef：kind/id/version 透传，avatarRef 存在时不传外部 avatar", () => {
    const vnode = renderAvatar({
      name: "X",
      avatarRef: { kind: "project", id: 7, version: 3 },
      size: 22,
      round: true,
    });
    const props = propsOf(vnode);
    expect(vnode.type).toBe(AvatarView);
    expect(props.kind).toBe("project");
    expect(props.id).toBe(7);
    expect(props.version).toBe(3);
    expect(props.avatar).toBeUndefined();
  });

  it("bordered 显式关闭时透传 false（默认交由 AvatarView 开启）", () => {
    const vnode = renderAvatar({ name: "X", size: 32, bordered: false });
    expect(propsOf(vnode).bordered).toBe(false);

    const defaulted = renderAvatar({ name: "X", size: 32 });
    expect(propsOf(defaulted).bordered).toBeUndefined();
  });

  it("lazy 透传（默认传 undefined 由 AvatarView 关闭）", () => {
    const lazy = renderAvatar({ name: "X", size: 32, lazy: true });
    expect(propsOf(lazy).lazy).toBe(true);

    const defaulted = renderAvatar({ name: "X", size: 32 });
    expect(propsOf(defaulted).lazy).toBeUndefined();
  });
});
