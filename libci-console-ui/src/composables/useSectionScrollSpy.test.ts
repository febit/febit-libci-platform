/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { VueWrapper } from "@vue/test-utils";
import { mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { defineComponent, h, ref } from "vue";
import { useSectionScrollSpy } from "@/composables/useSectionScrollSpy";

type Spy = ReturnType<typeof useSectionScrollSpy<"a" | "b">>;

interface Rect {
  top: number;
  bottom: number;
}

/** Minimal host: two sections inside a scroll container, each with a heading child (sticky detection keys off the child's top edge). */
function makeHost(holder: { spy: Spy | null }) {
  return defineComponent({
    setup() {
      holder.spy = useSectionScrollSpy(["a", "b"] as const);
      return () =>
        h("div", { id: "scroller" }, [
          h("section", { "data-section": "a" }, [h("h3", "A")]),
          h("section", { "data-section": "b" }, [h("h3", "B")]),
        ]);
    },
  });
}

function requireEl(selector: string): HTMLElement {
  const el = document.querySelector(selector);
  if (!el) {
    throw new Error(`未找到元素 ${selector}`);
  }
  return el as HTMLElement;
}

function stubRect(el: Element, { top, bottom }: Rect): void {
  vi.spyOn(el, "getBoundingClientRect").mockReturnValue({
    top,
    bottom,
    height: bottom - top,
    left: 0,
    right: 0,
    width: 0,
    x: 0,
    y: top,
    toJSON: () => ({}),
  } as DOMRect);
}

function layout(key: string, section: Rect, head: Rect): void {
  const el = requireEl(`[data-section="${key}"]`);
  stubRect(el, section);
  const first = el.firstElementChild;
  if (!first) {
    throw new Error(`区块 ${key} 缺少标题子元素`);
  }
  stubRect(first, head);
}

describe("composables/useSectionScrollSpy (sticky detection)", () => {
  const holder: { spy: Spy | null } = { spy: null };
  let wrapper: VueWrapper | null = null;

  function spyOf(): Spy {
    if (!holder.spy) {
      throw new Error("composable 未初始化");
    }
    return holder.spy;
  }

  /** Detection is coalesced into rAF, so the result is readable only one frame after dispatching scroll. */
  async function scroll(): Promise<void> {
    requireEl("#scroller").dispatchEvent(new Event("scroll"));
    await new Promise<void>(resolve => requestAnimationFrame(() => resolve()));
  }

  beforeEach(() => {
    wrapper = mount(makeHost(holder), { attachTo: document.body });
    // Scroll container top = viewport top, matching the sticky `top: 0` reference.
    stubRect(requireEl("#scroller"), { top: 0, bottom: 800 });
  });

  afterEach(() => {
    wrapper?.unmount();
    wrapper = null;
    holder.spy = null;
  });

  it("no scroll: section tops below container top, nothing sticky", async () => {
    layout("a", { top: 0, bottom: 400 }, { top: 8, bottom: 40 });
    layout("b", { top: 500, bottom: 900 }, { top: 508, bottom: 540 });

    await scroll();

    expect(spyOf().stuckSection.value).toBeNull();
  });

  it("section top crosses container top: section becomes sticky", async () => {
    layout("a", { top: -100, bottom: 300 }, { top: -92, bottom: -60 });
    layout("b", { top: 400, bottom: 800 }, { top: 408, bottom: 440 });

    await scroll();

    expect(spyOf().stuckSection.value).toBe("a");
  });

  it("section scrolled out of container: no longer sticky", async () => {
    layout("a", { top: -300, bottom: -40 }, { top: -292, bottom: -260 });
    layout("b", { top: 200, bottom: 600 }, { top: 208, bottom: 240 });

    await scroll();

    expect(spyOf().stuckSection.value).toBeNull();
  });

  it("switch to next section: sticky moves along", async () => {
    layout("a", { top: -400, bottom: -100 }, { top: -392, bottom: -360 });
    layout("b", { top: -20, bottom: 500 }, { top: -12, bottom: 20 });

    await scroll();

    expect(spyOf().stuckSection.value).toBe("b");
  });

  it("section with padding uses title top, not section top, for detection", async () => {
    layout("a", { top: -4, bottom: 400 }, { top: 8, bottom: 40 });
    layout("b", { top: 500, bottom: 900 }, { top: 508, bottom: 540 });

    await scroll();

    expect(spyOf().stuckSection.value).toBeNull();
  });
});

describe("composables/useSectionScrollSpy (boundary cases)", () => {
  const holder: { spy: Spy | null } = { spy: null };
  let wrapper: VueWrapper | null = null;
  const containerRef = ref<HTMLElement | null>(null);
  const headerRef = ref<HTMLElement | null>(null);
  const rootRef = ref<HTMLElement | null>(null);

  function spyOf(): Spy {
    if (!holder.spy) {
      throw new Error("composable 未初始化");
    }
    return holder.spy;
  }

  function mountHost(options: Record<string, unknown>) {
    const Host = defineComponent({
      setup() {
        holder.spy = useSectionScrollSpy(["a", "b"] as const, { scrollContainer: containerRef, ...options } as never);
        return () =>
          h("div", { id: "scroller" }, [
            h("section", { "data-section": "a" }, [h("h3", "A")]),
            h("section", { "data-section": "b" }, [h("h3", "B")]),
          ]);
      },
    });
    return mount(Host, { attachTo: document.body });
  }

  function setup(options: Record<string, unknown> = {}, prep?: () => void) {
    containerRef.value = null;
    headerRef.value = null;
    rootRef.value = null;
    prep?.();
    wrapper = mountHost(options);
    containerRef.value = requireEl("#scroller");
  }

  async function scrollOnce(): Promise<void> {
    requireEl("#scroller").dispatchEvent(new Event("scroll"));
    await new Promise<void>(resolve => requestAnimationFrame(() => resolve()));
  }

  function stubScrollTo(el: Element) {
    const fn = vi.fn();
    (el as unknown as { scrollTo: typeof fn }).scrollTo = fn;
    return fn;
  }

  function defineBox(el: Element, box: { scrollHeight: number; scrollTop: number; clientHeight: number }) {
    for (const [key, value] of Object.entries(box)) {
      Object.defineProperty(el, key, { value, configurable: true });
    }
  }

  function fakeHeader(offsetHeight: number): HTMLElement {
    const el = document.createElement("div");
    Object.defineProperty(el, "offsetHeight", { value: offsetHeight, configurable: true });
    return el;
  }

  beforeEach(() => {
    vi.stubGlobal(
      "ResizeObserver",
      class {
        observe(): void {}

        disconnect(): void {}
      },
    );
  });

  afterEach(() => {
    wrapper?.unmount();
    wrapper = null;
    holder.spy = null;
  });

  it("scrollToSection positions by container geometry and highlights target", () => {
    setup();
    const scroller = requireEl("#scroller");
    stubRect(scroller, { top: 0, bottom: 800 });
    const scrollTo = stubScrollTo(scroller);
    layout("a", { top: 300, bottom: 700 }, { top: 300, bottom: 340 });

    spyOf().scrollToSection("a");

    expect(scrollTo).toHaveBeenCalledWith({ top: 284, behavior: "smooth" });
    expect(spyOf().activeSection.value).toBe("a");
  });

  it("scrollToSection accounts for sticky header height and custom offset", () => {
    setup({ header: headerRef, offset: 8 }, () => {
      headerRef.value = fakeHeader(40);
    });
    const scroller = requireEl("#scroller");
    stubRect(scroller, { top: 0, bottom: 800 });
    const scrollTo = stubScrollTo(scroller);
    layout("a", { top: 300, bottom: 700 }, { top: 300, bottom: 340 });

    spyOf().scrollToSection("a");

    expect(scrollTo).toHaveBeenCalledWith({ top: 252, behavior: "smooth" });
  });

  it("scrollToSection with missing target skips scroll and highlight", () => {
    setup();
    const scrollTo = stubScrollTo(requireEl("#scroller"));

    spyOf().scrollToSection("zzz" as never);

    expect(scrollTo).not.toHaveBeenCalled();
    expect(spyOf().activeSection.value).toBe("a");
  });

  it("hit detection switches early when previous section passes 1/4 (prev-rect ratio, not bottom)", async () => {
    setup();
    const scroller = requireEl("#scroller");
    stubRect(scroller, { top: 0, bottom: 800 });
    defineBox(scroller, { scrollHeight: 2000, scrollTop: 0, clientHeight: 800 });
    layout("a", { top: -100, bottom: -20 }, { top: -100, bottom: -60 });
    layout("b", { top: 60, bottom: 500 }, { top: 60, bottom: 100 });

    await scrollOnce();

    // b's top (60) is below the threshold (24), but a has scrolled past 1/4, so b matches early.
    expect(spyOf().activeSection.value).toBe("b");
  });

  it("bottom fallback forces last section when scrolled to container bottom", async () => {
    setup();
    const scroller = requireEl("#scroller");
    stubRect(scroller, { top: 0, bottom: 800 });
    layout("a", { top: 0, bottom: 400 }, { top: 0, bottom: 40 });
    layout("b", { top: 600, bottom: 900 }, { top: 600, bottom: 640 });

    defineBox(scroller, { scrollHeight: 1000, scrollTop: 0, clientHeight: 800 });
    await scrollOnce();
    expect(spyOf().activeSection.value).toBe("a");

    // Remaining scrollable distance < 4px, so the last section wins before crossing the threshold.
    defineBox(scroller, { scrollHeight: 1000, scrollTop: 200, clientHeight: 800 });
    await scrollOnce();
    expect(spyOf().activeSection.value).toBe("b");
  });

  it("headerVar writes header height to root CSS variable on mount", () => {
    const root = document.createElement("div");
    setup({ headerVar: "--libci-head", header: headerRef, root: rootRef }, () => {
      headerRef.value = fakeHeader(30);
      rootRef.value = root;
    });

    expect(root.style.getPropertyValue("--libci-head")).toBe("30px");
  });

  it("empty sectionKeys array throws explicitly", () => {
    expect(() => useSectionScrollSpy<string>([])).toThrow(/must not be empty/);
  });
});
