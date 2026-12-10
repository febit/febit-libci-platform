/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { DirectiveBinding, ObjectDirective } from "vue";
import { mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { vCan } from "@/directives/v-can";

const mocks = vi.hoisted(() => ({ can: vi.fn<(code: string) => boolean>() }));

vi.mock("@/stores/access", () => ({
  useAccessStore: () => ({ can: mocks.can }),
}));

// A Directive is an "object directive | function directive" union; this file only drives the object lifecycle hooks.
const objectDirective = vCan as ObjectDirective<HTMLElement, string | string[]>;

/** Mount a host component carrying the directive: modifiers must be static in the template (resolved at compile time). */
function mountWith(template: string, value: string | string[]) {
  return mount(
    {
      template,
      setup() {
        return { value };
      },
    },
    { global: { directives: { can: vCan } } },
  );
}

/** Drive the directive hooks directly, bypassing the template to cover the updated/unmounted branches. */
function standalone(el: HTMLElement, binding: Partial<DirectiveBinding>) {
  return {
    mounted: () => objectDirective.mounted!(el, binding as DirectiveBinding, null!, null!),
    updated: (next: Partial<DirectiveBinding>) => objectDirective.updated!(el, next as DirectiveBinding, null!, null!),
    unmounted: () => objectDirective.unmounted!(el, null!, null!, null!),
  };
}

describe("directives/v-can（权限显示门控）", () => {
  beforeEach(() => {
    mocks.can.mockReset();
    mocks.can.mockReturnValue(true);
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("单值：有权限保持显示，无权限 display:none", () => {
    const allowed = mountWith("<div v-can='value'/>", "project:this:repo:view");
    expect(allowed.element.style.display).toBe("");

    mocks.can.mockReturnValue(false);
    const denied = mountWith("<div v-can='value'/>", "project:this:repo:edit");
    expect(denied.element.style.display).toBe("none");
  });

  it("数组默认 every：全通过才显示", () => {
    mocks.can.mockImplementation(code => code !== "b");
    const wrapper = mountWith("<div v-can='value'/>", ["a", "b"]);
    expect(wrapper.element.style.display).toBe("none");

    mocks.can.mockReturnValue(true);
    const all = mountWith("<div v-can='value'/>", ["a", "b"]);
    expect(all.element.style.display).toBe("");
  });

  it("修饰符 .any：任一通过即显示", () => {
    mocks.can.mockImplementation(code => code === "b");
    const wrapper = mountWith("<div v-can.any='value'/>", ["a", "b"]);
    expect(wrapper.element.style.display).toBe("");
  });

  it("修饰符 .not：对单值取反", () => {
    mocks.can.mockReturnValue(false);
    const shown = mountWith("<div v-can.not='value'/>", "a");
    expect(shown.element.style.display).toBe("");

    mocks.can.mockReturnValue(true);
    const hidden = mountWith("<div v-can.not='value'/>", "a");
    expect(hidden.element.style.display).toBe("none");
  });

  it("修饰符 .not 与 .any 叠加：先 any 后取反", () => {
    mocks.can.mockImplementation(code => code === "b");
    const wrapper = mountWith("<div v-can.not.any='value'/>", ["a", "b"]);
    expect(wrapper.element.style.display).toBe("none");
  });

  it("updated：binding 变更后重新计算 display", () => {
    const el = document.createElement("div");
    const hooks = standalone(el, { value: "a", modifiers: {} });
    mocks.can.mockReturnValue(false);
    hooks.mounted();
    expect(el.style.display).toBe("none");

    mocks.can.mockReturnValue(true);
    hooks.updated({ value: "a", modifiers: {} });
    expect(el.style.display).toBe("");
  });

  it("updated：未经 mounted 的元素（无 ctx）安全跳过", () => {
    const el = document.createElement("div");
    expect(() => standalone(el, { value: "a", modifiers: {} }).updated({ value: "a", modifiers: {} })).not.toThrow();
    expect(el.style.display).toBe("");
  });

  it("unmounted：清理 ctx，后续 updated 不再改动元素", () => {
    const el = document.createElement("div");
    const hooks = standalone(el, { value: "a", modifiers: {} });
    hooks.mounted();
    hooks.unmounted();
    expect((el as unknown as Record<string, unknown>).__vCan).toBeUndefined();

    mocks.can.mockReturnValue(false);
    hooks.updated({ value: "a", modifiers: {} });
    expect(el.style.display).toBe("");
  });

  it("unmounted 幂等：未挂载元素卸载不抛错", () => {
    const el = document.createElement("div");
    expect(() => standalone(el, { value: "a", modifiers: {} }).unmounted()).not.toThrow();
  });
});
