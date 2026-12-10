/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import LoadingBars from "@/shared/components/ui/LoadingBars.vue";

const pauseAnimations = vi.fn();
const unpauseAnimations = vi.fn();

// jsdom has no SMIL, and the preference only reaches the icon through these two calls.
function stubReducedMotion(matches: boolean): void {
  vi.stubGlobal("matchMedia", () => ({
    matches,
    media: "(prefers-reduced-motion: reduce)",
    onchange: null,
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
    addListener: vi.fn(),
    removeListener: vi.fn(),
    dispatchEvent: vi.fn(),
  }));
}

beforeEach(() => {
  SVGSVGElement.prototype.pauseAnimations = pauseAnimations;
  SVGSVGElement.prototype.unpauseAnimations = unpauseAnimations;
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.clearAllMocks();
});

describe("shared/components/ui/LoadingBars", () => {
  it("按 size 渲染等边 SVG", () => {
    const svg = mount(LoadingBars, { props: { size: 18 } }).get("svg");
    expect(svg.attributes("width")).toBe("18");
    expect(svg.attributes("height")).toBe("18");
  });

  it("系统偏好减少动效时冻结 SMIL", () => {
    stubReducedMotion(true);
    mount(LoadingBars);
    expect(pauseAnimations).toHaveBeenCalled();
    expect(unpauseAnimations).not.toHaveBeenCalled();
  });

  it("未请求减少动效时保持运行", () => {
    stubReducedMotion(false);
    mount(LoadingBars);
    expect(pauseAnimations).not.toHaveBeenCalled();
    expect(unpauseAnimations).toHaveBeenCalled();
  });
});
