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

describe("composables/useSectionScrollSpy（吸顶判定）", () => {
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

  it("未滚动：区块顶在容器顶之下，无区块吸顶", async () => {
    layout("a", { top: 0, bottom: 400 }, { top: 8, bottom: 40 });
    layout("b", { top: 500, bottom: 900 }, { top: 508, bottom: 540 });

    await scroll();

    expect(spyOf().stuckSection.value).toBeNull();
  });

  it("区块顶越过容器顶：该区块视为吸顶", async () => {
    layout("a", { top: -100, bottom: 300 }, { top: -92, bottom: -60 });
    layout("b", { top: 400, bottom: 800 }, { top: 408, bottom: 440 });

    await scroll();

    expect(spyOf().stuckSection.value).toBe("a");
  });

  it("区块整体滚出容器：不再吸顶（其底部已越过判定线）", async () => {
    layout("a", { top: -300, bottom: -40 }, { top: -292, bottom: -260 });
    layout("b", { top: 200, bottom: 600 }, { top: 208, bottom: 240 });

    await scroll();

    expect(spyOf().stuckSection.value).toBeNull();
  });

  it("切换到次区块：吸顶随之转移", async () => {
    layout("a", { top: -400, bottom: -100 }, { top: -392, bottom: -360 });
    layout("b", { top: -20, bottom: 500 }, { top: -12, bottom: 20 });

    await scroll();

    expect(spyOf().stuckSection.value).toBe("b");
  });

  it("区块自带内边距：按标题顶边而非区块顶边判定（不提前亮起）", async () => {
    layout("a", { top: -4, bottom: 400 }, { top: 8, bottom: 40 });
    layout("b", { top: 500, bottom: 900 }, { top: 508, bottom: 540 });

    await scroll();

    expect(spyOf().stuckSection.value).toBeNull();
  });
});

describe("composables/useSectionScrollSpy（边界补充）", () => {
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

  it("scrollToSection：按容器几何定位（区块顶 - 容器顶 + 滚动量 - offset）并高亮目标", () => {
    setup();
    const scroller = requireEl("#scroller");
    stubRect(scroller, { top: 0, bottom: 800 });
    const scrollTo = stubScrollTo(scroller);
    layout("a", { top: 300, bottom: 700 }, { top: 300, bottom: 340 });

    spyOf().scrollToSection("a");

    expect(scrollTo).toHaveBeenCalledWith({ top: 284, behavior: "smooth" });
    expect(spyOf().activeSection.value).toBe("a");
  });

  it("scrollToSection：补偿 sticky 头部高度与自定义 offset", () => {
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

  it("scrollToSection：目标区块不存在 → 不滚动、不改高亮", () => {
    setup();
    const scrollTo = stubScrollTo(requireEl("#scroller"));

    spyOf().scrollToSection("zzz" as never);

    expect(scrollTo).not.toHaveBeenCalled();
    expect(spyOf().activeSection.value).toBe("a");
  });

  it("命中判定：上一区块滚过 1/4 即提前切换（prev-rect 比例，非触底）", async () => {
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

  it("触底兜底：滚到容器底部时强制命中末节", async () => {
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

  it("headerVar：挂载时把头部高度写入 root 的 CSS 变量", () => {
    const root = document.createElement("div");
    setup({ headerVar: "--libci-head", header: headerRef, root: rootRef }, () => {
      headerRef.value = fakeHeader(30);
      rootRef.value = root;
    });

    expect(root.style.getPropertyValue("--libci-head")).toBe("30px");
  });

  it("sectionKeys 为空数组：显式抛出（契约：调用方必传非空）", () => {
    expect(() => useSectionScrollSpy<string>([])).toThrow(/must not be empty/);
  });
});
