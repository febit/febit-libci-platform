/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// Real-browser guard: if a Naive upgrade renames the button metric variables, action groups silently fall back
// to Naive medium buttons.
import type { VueWrapper } from "@vue/test-utils";
import { mount } from "@vue/test-utils";
import { NButton } from "naive-ui";
import { h } from "vue";
import { afterEach, describe, expect, it } from "vitest";
// tokens.css is imported by main.ts, not by global.css: the button rules use --space-md/--space-sm for padding.
import "@/styles/tokens.css";
import "@/styles/global.css";

interface Hosted {
  host: HTMLElement;
  wrapper: VueWrapper;
}

const mounted: Hosted[] = [];

/** A medium button with icon + label, the shape the action column renders */
function mountButton(compact: boolean): Hosted {
  const host = document.createElement("div");
  host.className = compact ? "libci-actions libci-actions--compact" : "libci-actions";
  document.body.appendChild(host);

  const wrapper = mount(NButton, {
    attachTo: host,
    props: { type: "primary" },
    slots: { default: () => "edit", icon: () => h("svg") },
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

describe("action group button sizes (real browser)", () => {
  it("compact column: 26px height, 8px padding, 10px icon", () => {
    const { host } = mountButton(true);
    const button = styleOf(host, ".n-button");

    expect(button.height).toBe("26px");
    expect(button.paddingLeft).toBe("8px");
    expect(styleOf(host, ".n-button__icon").fontSize).toBe("10px");
  });

  it("normal action group: 30px height, 12px padding", () => {
    const { host } = mountButton(false);
    const button = styleOf(host, ".n-button");

    expect(button.height).toBe("30px");
    expect(button.paddingLeft).toBe("12px");
  });
});
