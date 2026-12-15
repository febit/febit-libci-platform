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

describe("shared/components/ui/CopyableText (copyable text)", () => {
  beforeEach(() => {
    mocks.copy.mockReset();
    mocks.copy.mockResolvedValue(true);
  });

  it("with value -> shows text and copy button", () => {
    const wrapper = mountCopy({ value: "abc123" });
    expect(wrapper.find(".libci-copyable__text").text()).toBe("abc123");
    expect(buttonOf(wrapper).exists()).toBe(true);
  });

  it("empty value -> placeholder, no copy button", () => {
    for (const value of [undefined, null, ""]) {
      const wrapper = mountCopy({ value });
      expect(wrapper.find(".libci-copyable__text").text()).toBe("—");
      expect(buttonOf(wrapper).exists()).toBe(false);
    }
  });

  it("custom placeholder works", () => {
    const wrapper = mountCopy({ value: null, placeholder: "N/A" });
    expect(wrapper.find(".libci-copyable__text").text()).toBe("N/A");
  });

  it("copy -> delegates to useCopyClipboard, no own success state", async () => {
    const wrapper = mountCopy({ value: "abc" });
    await buttonOf(wrapper).trigger("click");

    expect(mocks.copy).toHaveBeenCalledWith("abc");
    expect(typeOf(wrapper)).toBe("n-button--default-type");
    expect(wrapper.find(".libci-status-pop").exists()).toBe(false);
  });

  it("copyable=false -> no copy button even with value", () => {
    const wrapper = mountCopy({ value: "abc", copyable: false });
    expect(wrapper.find(".libci-copyable__text").text()).toBe("abc");
    expect(buttonOf(wrapper).exists()).toBe(false);
  });

  it("mono -> adds mono class", () => {
    expect(mountCopy({ value: "a", mono: true }).find(".libci-copyable__text").classes()).toContain("libci-mono");
    expect(mountCopy({ value: "a", mono: false }).find(".libci-copyable__text").classes()).not.toContain("libci-mono");
  });

  it("title attribute carries full value", () => {
    const wrapper = mountCopy({ value: "truncated-value" });
    expect(wrapper.find(".libci-copyable__text").attributes("title")).toBe("truncated-value");
  });

  it("tone=danger -> adds danger class", () => {
    expect(mountCopy({ value: "secret", tone: "danger" }).find(".libci-copyable__text").classes()).toContain(
      "libci-copyable__text--danger",
    );
    expect(mountCopy({ value: "secret" }).find(".libci-copyable__text").classes()).not.toContain(
      "libci-copyable__text--danger",
    );
  });

  it("wrap -> adds wrap class", () => {
    const wrapped = mountCopy({ value: "/very/long/path", wrap: true }).find(".libci-copyable__text");
    const plain = mountCopy({ value: "/very/long/path" }).find(".libci-copyable__text");

    expect(wrapped.classes()).toContain("libci-copyable__text--wrap");
    expect(plain.classes()).not.toContain("libci-copyable__text--wrap");
  });

  it("href -> renders link, copy button stays", () => {
    const wrapper = mountCopy({ value: "https://api.example.com", href: "https://api.example.com" });
    const link = wrapper.find("a.libci-copyable__text");

    expect(link.attributes("href")).toBe("https://api.example.com");
    expect(link.attributes("rel")).toBe("noopener");
    expect(link.attributes("target")).toBe("_blank");
    expect(buttonOf(wrapper).exists()).toBe(true);
  });

  it("no href -> text stays span", () => {
    expect(mountCopy({ value: "jdbc:postgresql://db/app" }).find("a").exists()).toBe(false);
  });
});
