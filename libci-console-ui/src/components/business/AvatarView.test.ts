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

describe("components/business/AvatarView (avatar display and fallback)", () => {
  beforeEach(() => {
    loadAvatarSrc.mockReset();
    loadAvatarSrc.mockResolvedValue(undefined);
  });

  it("no image/version -> letter fallback, '?' for empty name, no img", () => {
    const w = mountAvatar({ name: "" });
    expect(w.find("img").exists()).toBe(false);
    expect(w.text()).toContain("?");
  });

  it("single name -> first letter upper, second lower", () => {
    const w = mountAvatar({ name: "AlphaZulu" });
    expect(w.text()).toContain("Al");
    expect(w.find("img").exists()).toBe(false);
  });

  it("multi-part name -> initials up to 3", () => {
    const w = mountAvatar({ name: "john-doe" });
    expect(w.text()).toContain("JD");
  });

  it("external avatar URL (no version) -> used as src", () => {
    const w = mountAvatar({ name: "Bob", avatar: "https://cdn.example/x.png" });
    expect(w.find("img").attributes("src")).toBe("https://cdn.example/x.png");
  });

  it("external avatar load error -> letter fallback", async () => {
    const w = mountAvatar({ name: "Bob", avatar: "https://cdn.example/x.png" });
    await w.find("img").trigger("error");

    expect(w.find("img").exists()).toBe(false);
    expect(w.text()).toContain("Bo");
  });

  it("version>0 + kind/id -> fetches blob via auth", async () => {
    loadAvatarSrc.mockResolvedValue("blob:custom");
    const w = mountAvatar({ name: "Bob", kind: "account", id: 1, version: 2 });

    await flushPromises();
    await w.vm.$nextTick();

    expect(loadAvatarSrc).toHaveBeenCalledWith("account", 1, 2, 64);
    expect(w.find("img").attributes("src")).toBe("blob:custom");
  });

  it("versioned load error -> letter fallback", async () => {
    const w = mountAvatar({ name: "Bob", kind: "account", id: 1, version: 2 });

    await flushPromises();
    await w.vm.$nextTick();

    expect(w.find("img").exists()).toBe(false);
    expect(w.text()).toContain("Bo");
  });

  it("version=0 -> no custom avatar, no fetch", async () => {
    const w = mountAvatar({ name: "Bob", kind: "account", id: 1, version: 0 });

    await flushPromises();

    expect(loadAvatarSrc).not.toHaveBeenCalled();
    expect(w.find("img").exists()).toBe(false);
  });

  it("size >=128 -> uses 256 tier", async () => {
    loadAvatarSrc.mockResolvedValue("blob:big");
    const w = mountAvatar({ name: "Bob", kind: "account", id: 7, version: 1, size: 200 });

    await flushPromises();
    await w.vm.$nextTick();

    expect(loadAvatarSrc).toHaveBeenCalledWith("account", 7, 1, 256);
  });
});
