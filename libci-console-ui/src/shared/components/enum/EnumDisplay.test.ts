/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { EnumItem } from "@/domain/enums";
import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vitest";

const mocks = vi.hoisted(() => ({ themeMode: { value: "light" as "light" | "dark" } }));

vi.mock("@/shared/composables/useThemeMode", () => ({
  useThemeMode: () => mocks.themeMode,
}));

const Icon = { name: "StubIcon", template: "<i class='stub-icon'/>" };

const OPTIONS = {
  RUNNING: { label: () => "Running", icon: Icon, iconColor: "#0ea5e9", color: "#0ea5e9" },
  SUCCESS: { label: () => "Success", color: "#22c55e" },
  PLAIN: { label: () => "Plain" },
  FORCED_TAG: { label: () => "Forced", icon: Icon, asTag: true, color: "#a855f7" },
  NUMERIC: { value: 10, label: () => "Numeric" },
} as unknown as Record<string, EnumItem>;

function display(props: Record<string, unknown>) {
  return mount(EnumDisplay, { props: { options: OPTIONS, ...props } });
}

describe("shared/components/ui/EnumDisplay (enum display)", () => {
  it("no icon -> renders Tag", () => {
    const w = display({ value: "SUCCESS" });
    expect(w.find(".n-tag").exists()).toBe(true);
    expect(w.text()).toContain("Success");
  });

  it("with icon -> renders icon + label, not Tag", () => {
    const w = display({ value: "RUNNING" });
    expect(w.find(".n-tag").exists()).toBe(false);
    expect(w.find(".libci-enum-display--icon").exists()).toBe(true);
    expect(w.find(".stub-icon").exists()).toBe(true);
    expect(w.find(".libci-enum-display__label").text()).toBe("Running");
  });

  it("asTag=true -> forces Tag with icon", () => {
    const w = display({ value: "FORCED_TAG" });
    expect(w.find(".n-tag").exists()).toBe(true);
    expect(w.find(".libci-enum-display__tag-icon").exists()).toBe(true);
  });

  it("numeric value -> looks up label by value", () => {
    const w = display({ value: 10 });
    expect(w.text()).toContain("Numeric");
  });

  it("unknown value -> falls back to raw string", () => {
    const w = display({ value: "GHOST" });
    expect(w.find(".libci-enum-display").text()).toBe("GHOST");
    expect(w.find(".n-tag").exists()).toBe(false);
  });

  it("empty value -> renders empty placeholder", () => {
    for (const value of [null, undefined]) {
      const w = display({ value });
      expect(w.find(".n-tag").exists()).toBe(false);
      expect(w.text().trim()).toBe("");
    }
  });

  it("passes icon size and color", () => {
    const w = display({ value: "RUNNING", iconSize: 24 });
    const icon = w.find(".stub-icon");
    expect(icon.attributes("width")).toBe("24");
    expect(icon.attributes("height")).toBe("24");
    expect(icon.attributes("color")).toBe("#0ea5e9");
  });

  const tagHtml = (props: Record<string, unknown>) =>
    display({ value: "SUCCESS", ...props })
      .find(".n-tag")
      .html();

  it("color drives custom Tag styling", () => {
    expect(tagHtml({})).not.toBe(tagHtml({ value: "PLAIN" }));
  });

  it("closable -> Tag renders close button", () => {
    expect(display({ value: "SUCCESS", closable: true }).find(".n-tag__close").exists()).toBe(true);
    expect(display({ value: "SUCCESS" }).find(".n-tag__close").exists()).toBe(false);
  });

  it("size / round / bordered affect rendering", () => {
    const base = tagHtml({});
    expect(tagHtml({ size: "large" })).not.toBe(base);
    expect(tagHtml({ round: true })).not.toBe(base);
    expect(tagHtml({ bordered: false })).not.toBe(base);
  });

  it("dark theme -> colors recompute", () => {
    const light = tagHtml({});
    mocks.themeMode.value = "dark";
    const dark = tagHtml({});
    mocks.themeMode.value = "light";

    expect(dark).not.toBe(light);
  });
});
