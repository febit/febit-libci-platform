/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { mount } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vitest";

const mocks = vi.hoisted(() => ({ copy: vi.fn<() => Promise<boolean>>() }));

// Clipboard/message APIs are unreliable under jsdom: replace the whole dependency layer.
vi.mock("@/shared/composables/useCopyClipboard", () => ({
  useCopyClipboard: () => ({ copy: mocks.copy }),
}));

vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n();
});

function mountCopy(props: Record<string, unknown> = {}) {
  return mount(CopyableText, { props });
}

const buttonOf = (wrapper: ReturnType<typeof mountCopy>) => wrapper.find("button.n-button");

function typeOf(wrapper: ReturnType<typeof mountCopy>) {
  return buttonOf(wrapper)
    .classes()
    .find(c => c.endsWith("-type"));
}

describe("shared/components/ui/CopyableText（可复制文本）", () => {
  beforeEach(() => {
    mocks.copy.mockReset();
    mocks.copy.mockResolvedValue(true);
  });

  it("有值 → 展示文本并挂载复制按钮", () => {
    const wrapper = mountCopy({ value: "abc123" });
    expect(wrapper.find(".libci-copyable__text").text()).toBe("abc123");
    expect(buttonOf(wrapper).exists()).toBe(true);
  });

  it("空值 → 回落占位符，且不渲染复制按钮", () => {
    for (const value of [undefined, null, ""]) {
      const wrapper = mountCopy({ value });
      expect(wrapper.find(".libci-copyable__text").text()).toBe("—");
      expect(buttonOf(wrapper).exists()).toBe(false);
    }
  });

  it("自定义 placeholder 生效", () => {
    const wrapper = mountCopy({ value: null, placeholder: "N/A" });
    expect(wrapper.find(".libci-copyable__text").text()).toBe("N/A");
  });

  it("复制 → 只委托 useCopyClipboard 反馈，不自带成功态", async () => {
    const wrapper = mountCopy({ value: "abc" });
    await buttonOf(wrapper).trigger("click");

    expect(mocks.copy).toHaveBeenCalledWith("abc");
    expect(typeOf(wrapper)).toBe("n-button--default-type");
    expect(wrapper.find(".libci-status-pop").exists()).toBe(false);
  });

  it("copyable=false → 有值也不渲染复制按钮", () => {
    const wrapper = mountCopy({ value: "abc", copyable: false });
    expect(wrapper.find(".libci-copyable__text").text()).toBe("abc");
    expect(buttonOf(wrapper).exists()).toBe(false);
  });

  it("mono → 文本附加等宽类", () => {
    expect(mountCopy({ value: "a", mono: true }).find(".libci-copyable__text").classes()).toContain("libci-mono");
    expect(mountCopy({ value: "a", mono: false }).find(".libci-copyable__text").classes()).not.toContain("libci-mono");
  });

  it("文本 title 携带完整值（悬停可读被截断内容）", () => {
    const wrapper = mountCopy({ value: "truncated-value" });
    expect(wrapper.find(".libci-copyable__text").attributes("title")).toBe("truncated-value");
  });

  it("tone=danger → 文本附加危险色类（敏感明文强调）", () => {
    expect(mountCopy({ value: "secret", tone: "danger" }).find(".libci-copyable__text").classes()).toContain(
      "libci-copyable__text--danger",
    );
    expect(mountCopy({ value: "secret" }).find(".libci-copyable__text").classes()).not.toContain(
      "libci-copyable__text--danger",
    );
  });

  it("wrap → 文本附加换行类（长值不截断）", () => {
    const wrapped = mountCopy({ value: "/very/long/path", wrap: true }).find(".libci-copyable__text");
    const plain = mountCopy({ value: "/very/long/path" }).find(".libci-copyable__text");

    expect(wrapped.classes()).toContain("libci-copyable__text--wrap");
    expect(plain.classes()).not.toContain("libci-copyable__text--wrap");
  });

  it("href → 文本渲染为链接，复制按钮照旧", () => {
    const wrapper = mountCopy({ value: "https://api.example.com", href: "https://api.example.com" });
    const link = wrapper.find("a.libci-copyable__text");

    expect(link.attributes("href")).toBe("https://api.example.com");
    expect(link.attributes("rel")).toBe("noopener");
    expect(link.attributes("target")).toBe("_blank");
    expect(buttonOf(wrapper).exists()).toBe(true);
  });

  it("无 href → 文本仍是 span，不是链接", () => {
    expect(mountCopy({ value: "jdbc:postgresql://db/app" }).find("a").exists()).toBe(false);
  });
});
