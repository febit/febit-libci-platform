/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// Real-browser guards for text selection: a list re-window unmounts the anchor row (the browser then re-anchors the
// selection at the topmost rendered row), and a standing elastic-pull transform paints the rows away from their
// layout position. Both make a press select lines away from the pointer.
import type { VueWrapper } from "@vue/test-utils";
import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, describe, expect, it } from "vitest";
import i18n from "@/shared/i18n";
import type { Slice } from "@/shared/trace/buffer";
import type { TraceSink, TraceSource } from "@/shared/trace/source";
import LcTraceLogViewer from "@/shared/trace/LcTraceLogViewer.vue";
import "@/styles/global.css";

const ROW = ".libci-trace-log-viewer__row";

const LINES = 400;

/** Wider than the 900px host: the row clips it, which is what the hover preview is for. */
const LONG_TAIL = "the quick brown fox jumps over the lazy dog ".repeat(8);

function makeSlice(anchor: number, count: number, longLines = false, finished = false): Slice {
  return {
    lines: Array.from({ length: count }, (_, i) => ({
      text: longLines ? `line-${anchor + i} ${LONG_TAIL}` : `line-${anchor + i} the quick brown fox jumps`,
    })),
    anchor,
    total: anchor + count - 1,
    finished,
    before: anchor > 1 ? anchor - 1 : null,
  };
}

/** `hangOlder` keeps the earlier-lines request pending, so the pull-load state can be observed. */
function createSource(hangOlder = false, longLines = false, lines = LINES, finished = false) {
  let sink: TraceSink | null = null;
  const first = hangOlder ? 1001 : 1;
  let next = first + lines;
  const requests = { older: 0 };
  const source: TraceSource = {
    subscribe(s: TraceSink) {
      sink = s;
      s.onSnapshot(makeSlice(first, lines, longLines, finished));
      return {
        dispose: () => {},
      };
    },
    fetchBefore: () => {
      requests.older += 1;
      return hangOlder ? new Promise<Slice>(() => {}) : Promise.resolve(makeSlice(1, 0));
    },
    fetchLatest: async () => makeSlice(1, 0),
  };
  return {
    source,
    requests,
    push(count = 1): void {
      sink?.onSlice(makeSlice(next, count, longLines));
      next += count;
    },
  };
}

interface Hosted {
  host: HTMLElement;
  wrapper: VueWrapper;
}

const mounted: Hosted[] = [];

function mountViewer(
  options: { hangOlder?: boolean; longLines?: boolean; lines?: number; finished?: boolean } = {},
): Hosted & {
  list: HTMLElement;
  requests: { older: number };
  source: { push: (n?: number) => void };
} {
  const host = document.createElement("div");
  host.style.cssText = "display:flex;flex-direction:column;height:420px;width:900px";
  document.body.appendChild(host);

  const { source, requests, push } = createSource(
    options.hangOlder,
    options.longLines,
    options.lines,
    options.finished,
  );
  const wrapper = mount(LcTraceLogViewer, {
    props: { source },
    global: { plugins: [i18n] },
  });
  host.appendChild(wrapper.element as HTMLElement);

  const hosted = { host, wrapper };
  mounted.push(hosted);
  const list = host.querySelector<HTMLElement>(".v-vl");
  if (!list) {
    throw new Error("virtual list viewport is missing");
  }
  return { ...hosted, list, requests, source: { push } };
}

async function settleLayout(): Promise<void> {
  await flushPromises();
  for (let i = 0; i < 2; i++) {
    await new Promise<void>(resolve => requestAnimationFrame(() => resolve()));
  }
}

function rows(host: HTMLElement): HTMLElement[] {
  return [...host.querySelectorAll<HTMLElement>(ROW)];
}

function pullUp(list: HTMLElement): void {
  for (let i = 0; i < 3; i++) {
    list.dispatchEvent(new WheelEvent("wheel", { bubbles: true, cancelable: true, deltaY: -80 }));
  }
}

function centerOf(el: HTMLElement): { x: number; y: number } {
  const rect = el.getBoundingClientRect();
  return { x: rect.left + rect.width / 2, y: rect.top + rect.height / 2 };
}

function pressRow(row: HTMLElement): void {
  const { x, y } = centerOf(row);
  row.dispatchEvent(
    new PointerEvent("pointerdown", { bubbles: true, button: 0, clientX: x, clientY: y, pointerType: "mouse" }),
  );
}

function movePointerTo(target: HTMLElement | { x: number; y: number }): void {
  const { x, y } = "x" in target ? target : centerOf(target);
  document.dispatchEvent(new PointerEvent("pointermove", { bubbles: true, clientX: x, clientY: y }));
}

function releasePress(): void {
  document.dispatchEvent(new PointerEvent("pointerup", { bubbles: true }));
}

function hover(row: HTMLElement): void {
  row.dispatchEvent(new PointerEvent("pointerover", { bubbles: true, pointerType: "mouse" }));
}

function selectedKeys(host: HTMLElement): number[] {
  return [...host.querySelectorAll<HTMLElement>(`${ROW}.libci-trace-log-viewer__row--selected`)].map(el =>
    Number(el.dataset.key),
  );
}

function keyOf(row: HTMLElement | undefined): number {
  if (!row) {
    throw new Error("no rendered log row");
  }
  return Number(row.dataset.key);
}

afterEach(() => {
  for (const { wrapper, host } of mounted.splice(0)) {
    wrapper.unmount();
    host.remove();
  }
  document.getSelection()?.removeAllRanges();
});

describe("shared/trace/LcTraceLogViewer row selection (real browser)", () => {
  it("press and drag selects a row range, no native selection", async () => {
    const { host } = mountViewer();
    await settleLayout();

    const all = rows(host);
    const from = keyOf(all[5]);
    const to = keyOf(all[11]);
    pressRow(all[5] as HTMLElement);
    movePointerTo(all[11] as HTMLElement);
    releasePress();
    await settleLayout();

    const keys = selectedKeys(host);
    expect(keys.length).toBe(to - from + 1);
    expect(keys[0]).toBe(from);
    expect(keys[keys.length - 1]).toBe(to);
    // The browser never starts a selection of its own here, which is what made it drift before.
    expect(document.getSelection()?.isCollapsed ?? true).toBe(true);
  });

  it("pointer at bottom edge auto-scrolls and extends selection", async () => {
    const { host, list } = mountViewer();
    await settleLayout();

    // Leave room below, or there is nothing for the auto-scroll to reveal.
    list.scrollTop = 500;
    list.dispatchEvent(new Event("scroll"));
    await settleLayout();

    pressRow(rows(host)[10] as HTMLElement);
    const rect = list.getBoundingClientRect();
    movePointerTo({ x: rect.left + rect.width / 2, y: rect.bottom + 20 });

    const scrollTopBefore = list.scrollTop;
    await new Promise(resolve => setTimeout(resolve, 220));

    expect(list.scrollTop).toBeGreaterThan(scrollTopBefore);
    // Whichever rows the auto-scroll brought in, the last painted one is inside the range.
    const painted = rows(host);
    expect(selectedKeys(host)).toContain(keyOf(painted[painted.length - 1]));
    releasePress();
  });

  it("selection is by row number: survives scroll away and back", async () => {
    const { host, list } = mountViewer();
    await settleLayout();

    list.scrollTop = 400;
    list.dispatchEvent(new Event("scroll"));
    await settleLayout();

    const all = rows(host);
    pressRow(all[4] as HTMLElement);
    movePointerTo(all[8] as HTMLElement);
    releasePress();
    await settleLayout();
    const from = keyOf(all[4]);
    const to = keyOf(all[8]);
    expect(selectedKeys(host)).toHaveLength(to - from + 1);

    list.scrollTop = 4000;
    list.dispatchEvent(new Event("scroll"));
    await settleLayout();
    expect(selectedKeys(host)).not.toContain(from);

    list.scrollTop = 400;
    list.dispatchEvent(new Event("scroll"));
    await settleLayout();
    expect(selectedKeys(host)).toHaveLength(to - from + 1);
  });

  it("copies whole selected rows on Ctrl+C", async () => {
    const { host } = mountViewer();
    await settleLayout();

    const all = rows(host);
    pressRow(all[2] as HTMLElement);
    movePointerTo(all[3] as HTMLElement);
    releasePress();

    const data = new DataTransfer();
    document.dispatchEvent(new ClipboardEvent("copy", { bubbles: true, cancelable: true, clipboardData: data }));
    const lines = data.getData("text/plain").split("\n");
    expect(lines).toHaveLength(2);
    for (const line of lines) {
      expect(line).toMatch(/^line-\d+ the quick brown fox jumps$/);
    }
  });

  it("appended logs after drag do not scroll to bottom", async () => {
    const { host, list, source } = mountViewer();
    await settleLayout();

    const all = rows(host);
    pressRow(all[3] as HTMLElement);
    movePointerTo(all[6] as HTMLElement);
    releasePress();

    const pinned = list.scrollTop;
    source.push(2);
    await settleLayout();
    expect(list.scrollTop).toBe(pinned);
  });

  it("elastic transform affects content only, not viewport geometry", async () => {
    const { host, list, requests } = mountViewer({ hangOlder: true });
    await settleLayout();

    list.scrollTop = 0;
    list.dispatchEvent(new Event("scroll"));
    await settleLayout();

    const content = host.querySelector<HTMLElement>(".v-vl-items");
    if (!content) {
      throw new Error("virtual list content is missing");
    }
    const scrollHeight = list.scrollHeight;

    pullUp(list);

    // The bounce is painted on the content's transform: the viewport keeps no inline style, and no box offset (which
    // would grow the scrollable extent) is involved.
    expect(list.getAttribute("style") ?? "").toBe("");
    expect(content.style.transform).toContain("translateY(");
    expect(content.style.transition).toBe("none");
    expect(content.style.top).toBe("");

    // After the settle delay the release animates back: the transition is wanted here and nowhere else.
    await new Promise(resolve => setTimeout(resolve, 200));
    expect(content.style.transition).toContain("cubic-bezier");
    expect(content.style.transform).toContain("translateY");

    // Once the spring lands, no offset and no inline transition may survive.
    await new Promise(resolve => setTimeout(resolve, 250));
    expect(content.style.transform).toBe("");
    expect(content.style.transition).toBe("");
    expect(list.scrollTop).toBe(0);
    expect(list.scrollHeight).toBe(scrollHeight);
    expect(requests.older).toBe(1);
    expect(host.querySelector(".libci-trace-log-viewer__pull-indicator")).not.toBeNull();
  });
});

describe("shared/trace/LcTraceLogViewer long-line preview (real browser)", () => {
  const PEEK = ".libci-trace-log-viewer__peek";

  /** Longer than the preview delay plus a frame, short enough to keep the suite quick. */
  function afterHoverDelay(): Promise<void> {
    return new Promise(resolve => setTimeout(resolve, 300));
  }

  function lastRow(host: HTMLElement): HTMLElement {
    const all = rows(host);
    const row = all[all.length - 1];
    if (!row) {
      throw new Error("no rendered log rows");
    }
    return row;
  }

  it("hover shows full clipped text, scroll closes it", async () => {
    const { host, list } = mountViewer({ longLines: true });
    await settleLayout();

    const row = lastRow(host);
    // The native tooltip is what the preview replaces; it must not linger as a second, unstyled one.
    expect(row.getAttribute("title")).toBeNull();

    hover(row);
    await afterHoverDelay();

    const peek = host.querySelector<HTMLElement>(PEEK);
    if (!peek) {
      throw new Error("long line preview did not open");
    }
    expect(peek.textContent).toContain(`#${row.dataset.key}`);
    expect(peek.querySelector(".libci-trace-log-viewer__peek-text")?.textContent).toContain(LONG_TAIL.trim());
    // Inert: a press over the panel must still reach the row underneath.
    expect(getComputedStyle(peek).pointerEvents).toBe("none");

    list.dispatchEvent(new Event("scroll"));
    // The leave fade keeps the node mounted for its 200ms before it is removed.
    await afterHoverDelay();
    expect(host.querySelector(PEEK)).toBeNull();
  });

  it("short rows show no preview", async () => {
    const { host } = mountViewer();
    await settleLayout();

    hover(lastRow(host));
    await afterHoverDelay();
    expect(host.querySelector(PEEK)).toBeNull();
  });
});

describe("shared/trace/LcTraceLogViewer pull-down elastic (real browser)", () => {
  function content(host: HTMLElement): HTMLElement {
    const el = host.querySelector<HTMLElement>(".v-vl-items");
    if (!el) {
      throw new Error("virtual list content is missing");
    }
    return el;
  }

  function wheel(list: HTMLElement, deltaY: number): void {
    for (let i = 0; i < 3; i++) {
      list.dispatchEvent(new WheelEvent("wheel", { bubbles: true, cancelable: true, deltaY }));
    }
  }

  function wait(ms: number): Promise<void> {
    return new Promise(resolve => setTimeout(resolve, ms));
  }

  it("pull-up still stretches and bounces without scroll", async () => {
    // No scroll event ever fires here, so the gesture cannot rely on one to get bound.
    const { host, list } = mountViewer({ lines: 5 });
    await settleLayout();

    wheel(list, -80);
    await settleLayout();
    expect(content(host).style.transform).toBe("translateY(48px)");
    // Nothing earlier to load, so the band bounces without promising an earlier page.
    expect(host.querySelector(".libci-trace-log-viewer__pull-indicator")).toBeNull();

    await wait(200);
    expect(content(host).style.transition).toContain("cubic-bezier");
    expect(content(host).style.transform).toBe("translateY(0px)");

    await wait(250);
    expect(content(host).style.transform).toBe("");
    expect(content(host).style.transition).toBe("");
  });

  it("over-scroll at end stretches the other way and bounces", async () => {
    const { host, list } = mountViewer({ finished: true });
    await settleLayout();

    list.scrollTop = list.scrollHeight;
    list.dispatchEvent(new Event("scroll"));
    await settleLayout();

    wheel(list, 80);
    expect(content(host).style.transform).toBe("translateY(-48px)");

    await wait(200);
    expect(content(host).style.transition).toContain("cubic-bezier");
    expect(content(host).style.transform).toBe("translateY(0px)");
  });

  it("press during bounce still selects rows, bounce completes", async () => {
    const { host, list } = mountViewer({ lines: 40 });
    await settleLayout();

    list.scrollTop = 0;
    list.dispatchEvent(new Event("scroll"));
    await settleLayout();

    wheel(list, -80);
    await settleLayout();
    // The settle delay has elapsed and the spring is mid-flight.
    await wait(200);
    expect(content(host).style.transition).toContain("cubic-bezier");

    const row = rows(host)[3];
    if (!row) {
      throw new Error("no rendered log rows");
    }
    pressRow(row);
    releasePress();
    await settleLayout();
    expect(selectedKeys(host)).toEqual([keyOf(row)]);

    // The band still retires its own offset, which is what keeps the rows and the hit-testing in step.
    await wait(200);
    expect(content(host).style.transform).toBe("");
    expect(content(host).style.transition).toBe("");
  });
});
