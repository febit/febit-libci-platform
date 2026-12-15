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

describe("shared/components/ui/Chip (meta chip)", () => {
  it("defaults: small, round, no border", () => {
    const cls = classesOf();
    expect(cls).toContain("libci-chip--small");
    expect(cls).toContain("libci-chip--round");
    expect(cls).toContain("libci-chip--plain");
    expect(cls).toContain("libci-chip--default");
  });

  it("round=false -> square corners", () => {
    const cls = classesOf({ round: false });
    expect(cls).toContain("libci-chip--square");
    expect(cls).not.toContain("libci-chip--round");
  });

  it("bordered=true -> bordered, not plain", () => {
    const cls = classesOf({ bordered: true });
    expect(cls).toContain("libci-chip--bordered");
    expect(cls).not.toContain("libci-chip--plain");
  });

  it("size / tone map to modifier classes", () => {
    expect(classesOf({ size: "large" })).toContain("libci-chip--large");
    expect(classesOf({ size: "tiny" })).toContain("libci-chip--tiny");
    expect(classesOf({ tone: "success" })).toContain("libci-chip--success");
    expect(classesOf({ tone: "danger" })).toContain("libci-chip--danger");
    expect(classesOf({ tone: "queued" })).toContain("libci-chip--queued");
  });

  it("mono=false -> no mono class", () => {
    expect(classesOf({ mono: true })).toContain("libci-chip--mono");
    expect(classesOf({ mono: false })).not.toContain("libci-chip--mono");
  });

  it("custom color overrides tone palette", () => {
    const wrapper = mount(Chip, { props: { color: "#e11d48" } });
    const style = wrapper.attributes("style") ?? "";

    expect(style).toContain("--chip-fg: rgb(");
    expect(style).toContain("--chip-bg: rgb(");
    expect(style).toContain("--chip-border: rgb(");
  });

  it("no color -> no inline style", () => {
    const wrapper = mount(Chip);
    expect(wrapper.attributes("style")).toBeUndefined();
  });

  it("default slot renders as libci-chip__text", () => {
    const wrapper = mount(Chip, { slots: { default: "running" } });
    const text = wrapper.find(".libci-chip__text");
    expect(text.text()).toBe("running");
  });

  it("prefix slot renders before text", () => {
    const wrapper = mount(Chip, { slots: { prefix: "P", default: "main" } });
    const children = Array.from<Element>(wrapper.element.children).map(el => el.className.split(" ")[0]);
    expect(children).toEqual(["libci-chip__prefix", "libci-chip__text"]);
  });

  it("no default slot -> no text node", () => {
    const wrapper = mount(Chip, { props: { icon: { template: "<i class='fake-icon'/>" } } });
    expect(wrapper.find(".libci-chip__text").exists()).toBe(false);
    expect(wrapper.find(".libci-chip__icon").exists()).toBe(true);
  });

  it("icon=null -> no icon node", () => {
    const wrapper = mount(Chip, { slots: { default: "x" } });
    expect(wrapper.find(".libci-chip__icon").exists()).toBe(false);
  });
});
