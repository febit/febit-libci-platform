/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vitest";

function classesOf(props: Record<string, unknown> = {}, slots: Record<string, string> = {}): string[] {
  return mount(Chip, { props, slots }).classes();
}

describe("shared/components/ui/Chip（元信息胶囊）", () => {
  it("默认契约：小号 + 全圆角 + 无边框", () => {
    const cls = classesOf();
    expect(cls).toContain("libci-chip--small");
    expect(cls).toContain("libci-chip--round");
    expect(cls).toContain("libci-chip--plain");
    expect(cls).toContain("libci-chip--default");
  });

  it("round=false → 方形圆角（非同时出现 round 与 square）", () => {
    const cls = classesOf({ round: false });
    expect(cls).toContain("libci-chip--square");
    expect(cls).not.toContain("libci-chip--round");
  });

  it("bordered=true → bordered（与 plain 互斥）", () => {
    const cls = classesOf({ bordered: true });
    expect(cls).toContain("libci-chip--bordered");
    expect(cls).not.toContain("libci-chip--plain");
  });

  it("size / tone 直接映射为修饰符类", () => {
    expect(classesOf({ size: "large" })).toContain("libci-chip--large");
    expect(classesOf({ size: "tiny" })).toContain("libci-chip--tiny");
    expect(classesOf({ tone: "success" })).toContain("libci-chip--success");
    expect(classesOf({ tone: "danger" })).toContain("libci-chip--danger");
    expect(classesOf({ tone: "queued" })).toContain("libci-chip--queued");
  });

  it("mono 为布尔开关：false 时不产出对应类", () => {
    expect(classesOf({ mono: true })).toContain("libci-chip--mono");
    expect(classesOf({ mono: false })).not.toContain("libci-chip--mono");
  });

  it("自定义 color 覆盖 tone 调色板（三个 CSS 变量同源派生）", () => {
    const wrapper = mount(Chip, { props: { color: "#e11d48" } });
    const style = wrapper.attributes("style") ?? "";

    expect(style).toContain("--chip-fg: rgb(");
    expect(style).toContain("--chip-bg: rgb(");
    expect(style).toContain("--chip-border: rgb(");
  });

  it("未传 color → 不写行内样式（交由 tone 类控制）", () => {
    const wrapper = mount(Chip);
    expect(wrapper.attributes("style")).toBeUndefined();
  });

  it("默认插槽渲染为 libci-chip__text", () => {
    const wrapper = mount(Chip, { slots: { default: "running" } });
    const text = wrapper.find(".libci-chip__text");
    expect(text.text()).toBe("running");
  });

  it("prefix 插槽渲染在文本之前", () => {
    const wrapper = mount(Chip, { slots: { prefix: "P", default: "main" } });
    const children = Array.from<Element>(wrapper.element.children).map(el => el.className.split(" ")[0]);
    expect(children).toEqual(["libci-chip__prefix", "libci-chip__text"]);
  });

  it("无默认插槽时不渲染文本节点（纯图标胶囊）", () => {
    const wrapper = mount(Chip, { props: { icon: { template: "<i class='fake-icon'/>" } } });
    expect(wrapper.find(".libci-chip__text").exists()).toBe(false);
    expect(wrapper.find(".libci-chip__icon").exists()).toBe(true);
  });

  it("icon 为 null → 不渲染图标节点", () => {
    const wrapper = mount(Chip, { slots: { default: "x" } });
    expect(wrapper.find(".libci-chip__icon").exists()).toBe(false);
  });
});
