/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";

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

describe("shared/components/ui/LoadingDotsFade", () => {
  it("renders square SVG by size", () => {
    const svg = mount(LoadingDotsFade, { props: { size: 16 } }).get("svg");
    expect(svg.attributes("width")).toBe("16");
    expect(svg.attributes("height")).toBe("16");
  });

  it("freezes SMIL when reduced motion preferred", () => {
    stubReducedMotion(true);
    mount(LoadingDotsFade);
    expect(pauseAnimations).toHaveBeenCalled();
    expect(unpauseAnimations).not.toHaveBeenCalled();
  });

  it("keeps running without reduced motion preference", () => {
    stubReducedMotion(false);
    mount(LoadingDotsFade);
    expect(pauseAnimations).not.toHaveBeenCalled();
    expect(unpauseAnimations).toHaveBeenCalled();
  });
});
