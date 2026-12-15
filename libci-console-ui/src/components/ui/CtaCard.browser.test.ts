/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// Real-browser guard: the `wide` modifier must stay declared last, otherwise equal specificity lets the card form win.
import type { VueWrapper } from "@vue/test-utils";
import { mount } from "@vue/test-utils";
import { h } from "vue";
import { afterEach, describe, expect, it } from "vitest";
import CtaCard from "@/components/ui/CtaCard.vue";
import "@/styles/global.css";

interface Hosted {
  host: HTMLElement;
  wrapper: VueWrapper;
}

const mounted: Hosted[] = [];

function mountCard(wide: boolean): Hosted {
  const host = document.createElement("div");
  host.style.cssText = "display:flex;width:320px;height:200px";
  document.body.appendChild(host);

  const wrapper = mount(CtaCard, {
    attachTo: host,
    props: { label: "add pin", wide },
    slots: { icon: () => h("svg") },
  });

  const hosted = { host, wrapper };
  mounted.push(hosted);
  return hosted;
}

function parts(host: HTMLElement) {
  const root = host.querySelector<HTMLElement>(".libci-cta-card")!;
  return {
    root,
    content: root.querySelector<HTMLElement>(".n-button__content")!,
    icon: root.querySelector<HTMLElement>(".libci-cta-card__icon")!,
  };
}

function px(el: HTMLElement, prop: "minHeight" | "width"): number {
  return Number.parseFloat(getComputedStyle(el)[prop]);
}

afterEach(() => {
  for (const { wrapper, host } of mounted.splice(0)) {
    wrapper.unmount();
    host.remove();
  }
});

describe("components/ui/CtaCard two variants (real browser)", () => {
  it("card variant: vertical, 132px min height, 52px icon", () => {
    const { host } = mountCard(false);
    const card = parts(host);

    expect(getComputedStyle(card.content).flexDirection).toBe("column");
    expect(px(card.root, "minHeight")).toBe(132);
    expect(px(card.icon, "width")).toBe(52);
  });

  it("wide variant: modifier overrides card (horizontal, shorter, smaller icon, faded)", () => {
    const card = parts(mountCard(false).host);
    const banner = parts(mountCard(true).host);

    expect(getComputedStyle(banner.content).flexDirection).toBe("row");
    expect(px(banner.root, "minHeight")).toBeLessThan(px(card.root, "minHeight"));
    expect(px(banner.icon, "width")).toBeLessThan(px(card.icon, "width"));
    expect(Number.parseFloat(getComputedStyle(banner.root).opacity)).toBeLessThan(1);
    expect(Number.parseFloat(getComputedStyle(card.root).opacity)).toBe(1);
  });
});
