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

describe("directives/v-can (permission display gating)", () => {
  beforeEach(() => {
    mocks.can.mockReset();
    mocks.can.mockReturnValue(true);
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("single value: shows with permission, display:none without", () => {
    const allowed = mountWith("<div v-can='value'/>", "project:this:repo:view");
    expect(allowed.element.style.display).toBe("");

    mocks.can.mockReturnValue(false);
    const denied = mountWith("<div v-can='value'/>", "project:this:repo:edit");
    expect(denied.element.style.display).toBe("none");
  });

  it("array defaults to every: shows only if all pass", () => {
    mocks.can.mockImplementation(code => code !== "b");
    const wrapper = mountWith("<div v-can='value'/>", ["a", "b"]);
    expect(wrapper.element.style.display).toBe("none");

    mocks.can.mockReturnValue(true);
    const all = mountWith("<div v-can='value'/>", ["a", "b"]);
    expect(all.element.style.display).toBe("");
  });

  it("modifier .any: shows if any passes", () => {
    mocks.can.mockImplementation(code => code === "b");
    const wrapper = mountWith("<div v-can.any='value'/>", ["a", "b"]);
    expect(wrapper.element.style.display).toBe("");
  });

  it("modifier .not: inverts single value", () => {
    mocks.can.mockReturnValue(false);
    const shown = mountWith("<div v-can.not='value'/>", "a");
    expect(shown.element.style.display).toBe("");

    mocks.can.mockReturnValue(true);
    const hidden = mountWith("<div v-can.not='value'/>", "a");
    expect(hidden.element.style.display).toBe("none");
  });

  it("modifiers .not + .any: apply any then invert", () => {
    mocks.can.mockImplementation(code => code === "b");
    const wrapper = mountWith("<div v-can.not.any='value'/>", ["a", "b"]);
    expect(wrapper.element.style.display).toBe("none");
  });

  it("updated: recomputes display after binding change", () => {
    const el = document.createElement("div");
    const hooks = standalone(el, { value: "a", modifiers: {} });
    mocks.can.mockReturnValue(false);
    hooks.mounted();
    expect(el.style.display).toBe("none");

    mocks.can.mockReturnValue(true);
    hooks.updated({ value: "a", modifiers: {} });
    expect(el.style.display).toBe("");
  });

  it("updated: safely skips element without mounted ctx", () => {
    const el = document.createElement("div");
    expect(() => standalone(el, { value: "a", modifiers: {} }).updated({ value: "a", modifiers: {} })).not.toThrow();
    expect(el.style.display).toBe("");
  });

  it("unmounted: clears ctx, later updated leaves element untouched", () => {
    const el = document.createElement("div");
    const hooks = standalone(el, { value: "a", modifiers: {} });
    hooks.mounted();
    hooks.unmounted();
    expect((el as unknown as Record<string, unknown>).__vCan).toBeUndefined();

    mocks.can.mockReturnValue(false);
    hooks.updated({ value: "a", modifiers: {} });
    expect(el.style.display).toBe("");
  });

  it("unmounted is idempotent: no throw on unmounted element", () => {
    const el = document.createElement("div");
    expect(() => standalone(el, { value: "a", modifiers: {} }).unmounted()).not.toThrow();
  });
});
