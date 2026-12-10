/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vitest";
import PasswordStrength from "./PasswordStrength.vue";

// useI18n() is separate from the shared i18n instance, so both need their own mock.
vi.mock("vue-i18n", () => ({
  useI18n: () => ({ t: (key: string) => `T:${key}` }),
}));

function mountWith(props: { password?: string; personal?: string[] } = {}) {
  return mount(PasswordStrength, { props });
}

describe("shared/components/ui/PasswordStrength（密码强度评估条）", () => {
  it("未输入密码时不渲染任何评估", () => {
    expect(mountWith({ password: "" }).find(".libci-password-strength").exists()).toBe(false);
    expect(mountWith().find(".libci-password-strength").exists()).toBe(false);
  });

  it("段落恒为 4 段，填充段数与等级同源", () => {
    const weak = mountWith({ password: "123456" });
    expect(weak.findAll(".libci-password-strength__bar")).toHaveLength(4);
    expect(weak.findAll(".libci-password-strength__bar.is-filled")).toHaveLength(1);
    expect(weak.classes()).toContain("libci-password-strength--veryWeak");

    const fair = mountWith({ password: "Xk7mQ2pLr" });
    expect(fair.findAll(".libci-password-strength__bar.is-filled")).toHaveLength(3);
    expect(fair.classes()).toContain("libci-password-strength--fair");
  });

  it("只显示等级，不显示建议文案", () => {
    const wrapper = mountWith({ password: "123456" });
    expect(wrapper.text()).toContain("T:cmp.passwordStrength.level.veryWeak");
    expect(wrapper.text()).not.toContain("T:cmp.passwordStrength.suggestion.");
  });

  it("够强时显示满格等级", () => {
    const wrapper = mountWith({ password: "Tr0ub4dor&3xyz" });
    expect(wrapper.classes()).toContain("libci-password-strength--strong");
    expect(wrapper.findAll(".libci-password-strength__bar.is-filled")).toHaveLength(4);
    expect(wrapper.text()).toContain("T:cmp.passwordStrength.level.strong");
  });

  it("personal 参与判定：口令含用户名即降级", () => {
    const wrapper = mountWith({ password: "admin2026", personal: ["admin"] });
    expect(wrapper.classes()).toContain("libci-password-strength--veryWeak");
    expect(wrapper.text()).not.toContain("T:cmp.passwordStrength.suggestion.");
  });
});
