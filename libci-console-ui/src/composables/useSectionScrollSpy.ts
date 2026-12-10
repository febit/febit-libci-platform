/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Ref } from "vue";
import { computed, onBeforeUnmount, onMounted, ref, toValue, watch } from "vue";

export interface SectionScrollSpyOptions<K extends string> {
  /** Explicit scroll container; when omitted the nearest scrollable ancestor is detected on scroll. */
  scrollContainer?: Ref<HTMLElement | null>;
  /** Query scope for section lookup and geometry reference; falls back to scrollContainer, then document. */
  queryScope?: Ref<HTMLElement | null>;
  header?: Ref<HTMLElement | null>;
  headerVar?: string;
  root?: Ref<HTMLElement | null>;
  offset?: number;
  initial?: K;
}

export interface SectionScrollSpy<K extends string> {
  activeSection: Ref<K>;
  /** Section whose title has reached the scroll container top and not scrolled past yet; `null` when none. */
  stuckSection: Ref<K | null>;
  sectionEl: (key: K) => HTMLElement | null;
  scrollToSection: (key: K) => void;
}

/** Sections must be marked with `[data-section="<key>"]`. */
export function useSectionScrollSpy<K extends string>(
  sectionKeys: readonly K[] | Ref<readonly K[]> | (() => readonly K[]),
  options: SectionScrollSpyOptions<K> = {},
): SectionScrollSpy<K> {
  // A getter may legitimately start empty (sections arrive with an async payload); a static empty array is a bug.
  if (Array.isArray(sectionKeys) && sectionKeys.length === 0) {
    throw new Error("useSectionScrollSpy: sectionKeys must not be empty");
  }
  const keys = computed(() => toValue(sectionKeys));
  const activeSection = ref(options.initial ?? keys.value[0] ?? ("" as K)) as Ref<K>;
  watch(keys, list => {
    if (list.length > 0 && !list.includes(activeSection.value)) {
      activeSection.value = list[0] as K;
    }
  });
  // Explicit assertion: UnwrapRef prevents the generic K from being narrowed back to K.
  const stuckSection = ref<K | null>(null) as Ref<K | null>;
  const offset = options.offset ?? 16;
  const SPY_PREV_GONE_RATIO = 0.25;

  function scope(): HTMLElement | Document {
    return options.queryScope?.value ?? options.scrollContainer?.value ?? document;
  }

  function sectionEl(key: K): HTMLElement | null {
    return scope().querySelector<HTMLElement>(`[data-section="${key}"]`);
  }

  function headOffset(): number {
    return options.header?.value?.offsetHeight ?? 0;
  }

  function isDocScroller(el: EventTarget | null): boolean {
    return (
      el === document
      || el === window
      || el === document.scrollingElement
      || el === document.documentElement
      || el === document.body
    );
  }

  function getScroller(el: HTMLElement): HTMLElement {
    if (options.scrollContainer?.value) {
      return options.scrollContainer.value;
    }
    let node: HTMLElement | null = el.parentElement;
    while (node && node !== document.documentElement) {
      const cs = getComputedStyle(node);
      const scrollable = cs.overflowY === "auto" || cs.overflowY === "scroll" || cs.overflowY === "overlay";
      if (scrollable && node.scrollHeight > node.clientHeight) {
        return node;
      }
      node = node.parentElement;
    }
    return (document.scrollingElement as HTMLElement) ?? document.documentElement;
  }

  function scrollToSection(key: K) {
    const el = sectionEl(key);
    if (!el) {
      return;
    }
    const scroller = getScroller(el);
    const top =
      el.getBoundingClientRect().top
      - scroller.getBoundingClientRect().top
      + scroller.scrollTop
      - (headOffset() + offset);
    scroller.scrollTo({ top: Math.max(0, top), behavior: "smooth" });
    activeSection.value = key;
  }

  function runSpy(target: HTMLElement | null) {
    const queryScope = scope();
    if (!queryScope) {
      return;
    }
    const scroller =
      options.scrollContainer?.value
      ?? (target && !isDocScroller(target)
        ? target
        : ((document.scrollingElement as HTMLElement) ?? document.documentElement));
    const baseTop = isDocScroller(scroller) ? 0 : scroller.getBoundingClientRect().top;
    const threshold = baseTop + headOffset() + 24;
    const list = keys.value;
    if (list.length === 0) {
      // The sections disappeared (filtered payload): a leftover sticky title would point at nothing.
      stuckSection.value = null;
      return;
    }
    let current: K = list[0] as K;
    let stuck: K | null = null;
    let prevRect: DOMRect | null = null;
    for (const s of list) {
      const el = sectionEl(s);
      if (!el) {
        continue;
      }
      const rect = el.getBoundingClientRect();
      const headTop = (el.firstElementChild ?? el).getBoundingClientRect().top;
      if (headTop <= baseTop && rect.bottom > baseTop) {
        stuck = s;
      }
      const trigger = prevRect ? Math.min(rect.top, prevRect.top + prevRect.height * SPY_PREV_GONE_RATIO) : rect.top;
      if (trigger <= threshold) {
        current = s;
      }
      prevRect = rect;
    }
    if (scroller.scrollHeight - scroller.scrollTop - scroller.clientHeight < 4) {
      current = list[list.length - 1] as K;
    }
    activeSection.value = current;
    stuckSection.value = stuck;
  }

  // Coalesce to one run per frame: repeated geometry reads force synchronous layout.
  let spyFrame = 0;
  let pendingTarget: HTMLElement | null = null;

  function onScroll(e?: Event) {
    const t = e?.target ?? null;
    pendingTarget = t && !isDocScroller(t) ? (t as HTMLElement) : null;
    if (spyFrame) {
      return;
    }
    spyFrame = requestAnimationFrame(() => {
      spyFrame = 0;
      runSpy(pendingTarget);
    });
  }

  let headerObserver: ResizeObserver | null = null;

  function syncHeaderVar() {
    if (!options.headerVar || !options.root?.value) {
      return;
    }
    options.root.value.style.setProperty(options.headerVar, `${headOffset()}px`);
  }

  onMounted(() => {
    window.addEventListener("scroll", onScroll, true);
    if (options.headerVar && options.header?.value) {
      syncHeaderVar();
      headerObserver = new ResizeObserver(syncHeaderVar);
      headerObserver.observe(options.header.value);
    }
  });
  onBeforeUnmount(() => {
    window.removeEventListener("scroll", onScroll, true);
    headerObserver?.disconnect();
    if (spyFrame) {
      cancelAnimationFrame(spyFrame);
    }
  });

  return { activeSection, stuckSection, sectionEl, scrollToSection };
}
