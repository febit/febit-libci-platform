/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { flushPromises, mount } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vitest";

const loadAvatarSrc = vi.hoisted(() => vi.fn(async (): Promise<string | undefined> => undefined));

// Keeps the real exports so only loadAvatarSrc is stubbed, not the pure tier/hasAvatar logic.
vi.mock("@/api/avatar-resource", async importOriginal => ({
  ...(await importOriginal<typeof import("@/api/avatar-resource")>()),
  loadAvatarSrc,
}));

function mountAvatar(props: Record<string, unknown>) {
  return mount(AvatarView, { props });
}

describe("components/business/AvatarView（头像展示与回退）", () => {
  beforeEach(() => {
    loadAvatarSrc.mockReset();
    loadAvatarSrc.mockResolvedValue(undefined);
  });

  it("无图无版本 → 渲染字母回退（姓名为空回退 '?'），且无 img", () => {
    const w = mountAvatar({ name: "" });
    expect(w.find("img").exists()).toBe(false);
    expect(w.text()).toContain("?");
  });

  it("单字姓名 → 首字母大写 + 次字母小写", () => {
    const w = mountAvatar({ name: "AlphaZulu" });
    expect(w.text()).toContain("Al");
    expect(w.find("img").exists()).toBe(false);
  });

  it("多段姓名 → 取各段首字母（最多 3 个）", () => {
    const w = mountAvatar({ name: "john-doe" });
    expect(w.text()).toContain("JD");
  });

  it("外部直链 avatar（无版本）→ 直接作为 src 展示", () => {
    const w = mountAvatar({ name: "Bob", avatar: "https://cdn.example/x.png" });
    expect(w.find("img").attributes("src")).toBe("https://cdn.example/x.png");
  });

  it("外部直链加载失败 → 回退字母（externalError）", async () => {
    const w = mountAvatar({ name: "Bob", avatar: "https://cdn.example/x.png" });
    await w.find("img").trigger("error");

    expect(w.find("img").exists()).toBe(false);
    expect(w.text()).toContain("Bo");
  });

  it("version>0 + kind/id → 经鉴权 fetch 取 blob 展示", async () => {
    loadAvatarSrc.mockResolvedValue("blob:custom");
    const w = mountAvatar({ name: "Bob", kind: "account", id: 1, version: 2 });

    await flushPromises();
    await w.vm.$nextTick();

    expect(loadAvatarSrc).toHaveBeenCalledWith("account", 1, 2, 64);
    expect(w.find("img").attributes("src")).toBe("blob:custom");
  });

  it("版本化加载失败 → 回退字母", async () => {
    const w = mountAvatar({ name: "Bob", kind: "account", id: 1, version: 2 });

    await flushPromises();
    await w.vm.$nextTick();

    expect(w.find("img").exists()).toBe(false);
    expect(w.text()).toContain("Bo");
  });

  it("version=0 视为无自定义头像 → 不发起加载", async () => {
    const w = mountAvatar({ name: "Bob", kind: "account", id: 1, version: 0 });

    await flushPromises();

    expect(loadAvatarSrc).not.toHaveBeenCalled();
    expect(w.find("img").exists()).toBe(false);
  });

  it("尺寸 ≥128 → 取 256 档（avatarTier 契约）", async () => {
    loadAvatarSrc.mockResolvedValue("blob:big");
    const w = mountAvatar({ name: "Bob", kind: "account", id: 7, version: 1, size: 200 });

    await flushPromises();
    await w.vm.$nextTick();

    expect(loadAvatarSrc).toHaveBeenCalledWith("account", 7, 1, 256);
  });
});
