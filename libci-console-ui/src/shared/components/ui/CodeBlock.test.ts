/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vitest";
import CodeBlock from "./CodeBlock.vue";

vi.mock("vue-i18n", async importOriginal => ({
  ...(await importOriginal<typeof import("vue-i18n")>()),
  useI18n: () => ({ t: (key: string) => `T:${key}` }),
}));

vi.mock("@/shared/composables/useCopyClipboard", () => ({
  useCopyClipboard: () => ({ copy: vi.fn() }),
}));

describe("code block", () => {
  it("highlights the code and shows the language label", () => {
    const wrapper = mount(CodeBlock, {
      props: { code: "[[runners]]\n  id = 1", language: "toml", label: "toml" },
    });

    expect(wrapper.find(".libci-codeview__lang").text()).toBe("toml");
    const body = wrapper.find(".libci-codeview__body");
    expect(body.text()).toContain("[[runners]]");
    // The `ini` grammar (aliased as toml) tags section headers with hljs-section.
    expect(body.html()).toContain("hljs-section");
  });

  it("renders the shared empty state for empty code", () => {
    const wrapper = mount(CodeBlock, { props: { code: "", language: "toml" } });

    expect(wrapper.find(".libci-codeview__empty").text()).toBe("T:cmp.codeView.empty");
    expect(wrapper.find(".libci-codeview__body").exists()).toBe(false);
  });
});
