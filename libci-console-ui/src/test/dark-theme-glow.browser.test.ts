/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { VueWrapper } from "@vue/test-utils";
// Real-browser guard: re-adding a filter to `__content` silently restores one offscreen composited layer per button,
// which no type or lint gate can see; only the icon may keep `filter: drop-shadow()`.
import { mount } from "@vue/test-utils";
import { NButton } from "naive-ui";
import { h } from "vue";
import { afterEach, describe, expect, it } from "vitest";
// tokens.css is imported by main.ts, not by global.css: the glow values live in the token layer.
import "@/styles/tokens.css";
import "@/styles/global.css";

interface Hosted {
  host: HTMLElement;
  wrapper: VueWrapper;
}

const mounted: Hosted[] = [];

function mountButton(theme: "dark" | "light", labelled: boolean): Hosted {
  const host = document.createElement("div");
  host.setAttribute("data-theme", theme);
  document.body.appendChild(host);

  const wrapper = mount(NButton, {
    attachTo: host,
    props: { type: "primary" },
    slots: labelled ? { default: () => "save", icon: () => h("svg") } : { icon: () => h("svg") },
  });

  const hosted = { host, wrapper };
  mounted.push(hosted);
  return hosted;
}

function styleOf(host: HTMLElement, selector: string): CSSStyleDeclaration {
  return getComputedStyle(host.querySelector<HTMLElement>(selector)!);
}

afterEach(() => {
  for (const { wrapper, host } of mounted.splice(0)) {
    wrapper.unmount();
    host.remove();
  }
});

describe("dark button glow mechanism (real browser)", () => {
  it("text uses text-shadow: no filter layer", () => {
    const { host } = mountButton("dark", true);

    expect(styleOf(host, ".n-button__content").filter).toBe("none");
    expect(styleOf(host, ".n-button__content").textShadow).not.toBe("none");
  });

  it("icons use filter: drop-shadow", () => {
    const { host } = mountButton("dark", true);
    const iconOnly = mountButton("dark", false);

    expect(styleOf(host, ".n-button__icon").filter).toContain("drop-shadow");
    expect(styleOf(iconOnly.host, ".n-button__icon").filter).toContain("drop-shadow");
  });

  it("light theme has no glow", () => {
    const { host } = mountButton("light", true);

    expect(styleOf(host, ".n-button__content").textShadow).toBe("none");
    expect(styleOf(host, ".n-button__icon").filter).toBe("none");
  });
});
