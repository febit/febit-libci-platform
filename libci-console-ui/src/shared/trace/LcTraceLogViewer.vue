<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { VirtualListInst } from "naive-ui";
import type { ApplyMode, ApplyResult, ChangeKind, Slice } from "@/shared/trace/buffer";
import { TraceBufferCore } from "@/shared/trace/buffer";
import type { TraceLineMeta, TraceTimePrecision, TraceTimeZone } from "@/shared/trace/line";
import { formatTraceTime, parseTraceLine } from "@/shared/trace/line";
import type { TraceSource, TraceSubscription } from "@/shared/trace/source";
import type { TraceLine } from "@/shared/trace/types";
import type { AnsiSegment } from "@/shared/utils/ansi";
import { parseAnsi } from "@/shared/utils/ansi";
import type { AppError } from "@/shared/contract";
import LoadingDots from "@/shared/components/ui/LoadingDots.vue";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";
import { resolveErrorMessage } from "@/shared/i18n/errors";
import { normalizeError } from "@/shared/http/error";
import { downloadBlob } from "@/shared/utils/download";

const props = withDefaults(
  defineProps<{
    source: TraceSource;
    logFileName?: string;
  }>(),
  { logFileName: "log" },
);

const { t } = useI18n();
const core = new TraceBufferCore();

const lines = shallowRef<TraceLine[]>(core.lines);
const anchor = ref(core.anchor);
const before = ref<number | null>(core.before);
const total = ref(core.total);
const finished = ref(core.finished);
const rev = ref(core.rev);
const change = ref<ChangeKind>(core.change);

const origAnchor = ref<number | null>(null);
const origLen = ref(0);
const appendBoundaryKey = computed<number | null>(() => {
  const originAnchor = origAnchor.value;
  if (originAnchor == null) {
    return null;
  }
  const key = originAnchor + origLen.value;
  if (key < anchor.value || key >= anchor.value + lines.value.length) {
    return null;
  }
  return key;
});

const prependBoundaryLine = ref<number | null>(null);
const prependBoundaryKey = computed<number | null>(() => {
  const boundaryKey = prependBoundaryLine.value;
  if (boundaryKey == null) {
    return null;
  }
  if (boundaryKey < anchor.value || boundaryKey >= anchor.value + lines.value.length) {
    return null;
  }
  return boundaryKey;
});

const freshFromKey = ref<number | null>(null);
let freshTimer: number | null = null;

/**
 * The single write path from the buffer into the view. A mutation that skips it leaves every consumer on the previous
 * snapshot, silently.
 */
function commit<T>(mutate: () => T): T {
  const result = mutate();
  lines.value = core.lines;
  anchor.value = core.anchor;
  before.value = core.before;
  total.value = core.total;
  finished.value = core.finished;
  rev.value = core.rev;
  change.value = core.change;
  triggerRef(lines);
  return result;
}

function apply(slice: Slice, mode: ApplyMode, followTail: boolean): ApplyResult {
  const prevAnchor = core.anchor;
  const result = commit(() => core.apply(slice, mode, followTail));
  if (core.change === "replace") {
    origAnchor.value = core.anchor;
    origLen.value = core.lines.length;
    prependBoundaryLine.value = null;
  } else if (core.change === "prepend") {
    prependBoundaryLine.value = prevAnchor - 1;
  }
  if (core.change !== "append") {
    hidePeek();
  }
  if (mode === "append") {
    freshFromKey.value = appendBoundaryKey.value;
    if (freshTimer != null) {
      clearTimeout(freshTimer);
    }
    freshTimer = window.setTimeout(() => {
      freshFromKey.value = null;
    }, 1200);
  }
  return result;
}

function markFinished(): void {
  commit(() => core.markFinished());
}

function resetBuffer(): void {
  commit(() => core.reset());
}

/** `booting` until the first content, then whichever end the stream reached; the five are mutually exclusive. */
type StreamPhase = "booting" | "live" | "done" | "halted" | "failed";

const stickToBottom = ref(true);
/** An earlier page is in flight, whichever asked for it: the pager button or a released pull. */
const loading = ref(false);
const phase = ref<StreamPhase>("booting");
const streamError = ref<AppError | null>(null);
const olderError = ref<AppError | null>(null);

const live = computed(() => phase.value === "live");
const booting = computed(() => phase.value === "booting");

interface Interruption {
  error: AppError;
  /** Which slot raised it: the banner offers the action that can actually clear that slot. */
  source: "stream" | "older";
}

const interruption = computed<Interruption | null>(() => {
  if (live.value) {
    return null;
  }
  if (streamError.value) {
    return { error: streamError.value, source: "stream" };
  }
  if (olderError.value) {
    return { error: olderError.value, source: "older" };
  }
  return null;
});

const hasOlder = computed(() => before.value != null && !loading.value);

let subscription: TraceSubscription | null = null;
let sourceSeq = 0;

function dispose(): void {
  subscription?.dispose();
  subscription = null;
}

/** The snapshot settles the boot: content means live, an already-finished one is done, neither stays booting. */
function phaseAfterSnapshot(slice: Slice): void {
  if (slice.finished) {
    phase.value = "done";
  } else if (slice.lines.length > 0) {
    phase.value = "live";
  }
}

/** A slice proves the stream is alive: `done` stays done, and `halted` has no subscription left to feed it. */
function resumeLive(): void {
  if (phase.value === "done" || phase.value === "halted") {
    return;
  }
  phase.value = finished.value ? "done" : "live";
}

function start(): void {
  const seq = ++sourceSeq;
  dispose();
  resetBuffer();
  // A restart must not inherit a half-drawn rubber band from the previous source.
  resetPull();
  stickToBottom.value = true;
  phase.value = "booting";
  streamError.value = null;
  olderError.value = null;
  subscription = props.source.subscribe({
    onSnapshot: s => {
      apply(s, "replace", stickToBottom.value);
      phaseAfterSnapshot(s);
    },
    onSlice: s => {
      const r = apply(s, "append", stickToBottom.value);
      resumeLive();
      if (r.reload) {
        void realign(seq);
      } else if (r.tailDrop > 0) {
        haltStream();
      }
    },
    onFinished: () => {
      markFinished();
      phase.value = "done";
    },
    onError: e => {
      streamError.value = toStreamError(e, "cmp.traceLogViewer.feedback.streamInterrupted.title");
      phase.value = "failed";
    },
  });
}

/** The contextual copy only fills a CLIENT_ERROR without message (an uninformative failure). */
function toStreamError(e: unknown, fallbackKey: string): AppError {
  const err = normalizeError(e);
  return err.code === "CLIENT_ERROR" && !err.message ? { ...err, message: t(fallbackKey) } : err;
}

async function realign(seq: number = sourceSeq): Promise<void> {
  try {
    const s = await props.source.fetchLatest();
    if (seq !== sourceSeq) {
      return;
    }
    apply(s, "replace", stickToBottom.value);
  } catch (e: unknown) {
    if (seq !== sourceSeq) {
      return;
    }
    // The window could not be re-anchored, so further slices would append onto a gap: fail and stop consuming.
    streamError.value = toStreamError(e, "cmp.traceLogViewer.feedback.realignFailed.title");
    phase.value = "failed";
    dispose();
  }
}

function haltStream(): void {
  if (phase.value === "halted") {
    return;
  }
  // The subscription is gone.
  phase.value = "halted";
  dispose();
}

function goToLatest(): void {
  stickToBottom.value = true;
  if (phase.value === "halted") {
    start();
  }
}

function reconnect(): void {
  start();
}

function loadOlder(): Promise<void> {
  if (!hasOlder.value || before.value == null || loading.value) {
    return Promise.resolve();
  }
  const seq = sourceSeq;
  loading.value = true;
  olderError.value = null;
  return props.source
    .fetchBefore(before.value)
    .then(s => {
      if (seq === sourceSeq) {
        apply(s, "prepend", stickToBottom.value);
      }
    })
    .catch((e: unknown) => {
      if (seq !== sourceSeq) {
        return;
      }
      olderError.value = toStreamError(e, "cmp.traceLogViewer.feedback.loadEarlierFailed.title");
    })
    .finally(() => {
      loading.value = false;
      if (pull.value.kind === "loading") {
        clearSettleTimer();
        pull.value = { kind: "idle" };
      }
    });
}

const wrap = ref(false);
const ansiOn = ref(true);
const searchVisible = ref(false);
const channelFilter = ref<"all" | "O" | "E" | "I">("all");
const textFilter = ref("");
const textFilterTrimmed = computed(() => textFilter.value.trim());
const timePrecision = ref<TraceTimePrecision>("ms");
const timeZone = ref<TraceTimeZone>("local");
const timeShowDate = ref(false);

const statText = computed(() => {
  const parts: string[] = [];
  if (finished.value) {
    parts.push(t("cmp.traceLogViewer.totalLines", { total: total.value }));
  } else {
    parts.push(t("cmp.traceLogViewer.liveLines", { live: lines.value.length, total: total.value }));
  }
  if (channelFilter.value !== "all" || textFilterTrimmed.value) {
    const n = rows.value.length;
    if (channelFilter.value !== "all") {
      parts.push(t("cmp.traceLogViewer.channelFiltered", { n }));
    }
    if (textFilterTrimmed.value) {
      parts.push(t("cmp.traceLogViewer.textFiltered", { n }));
    }
  }
  return parts.join(" · ");
});

function updateTimeOpts(p: TraceTimePrecision, z: TraceTimeZone, d: boolean) {
  timePrecision.value = p;
  timeZone.value = z;
  timeShowDate.value = d;
}

function toggleSearch() {
  searchVisible.value = !searchVisible.value;
}

const ITEM_SIZE = 20;
const STICK_THRESHOLD = 24;

/** A 20px row clips well before this, whatever the viewport width. */
const PEEK_LINE_THRESHOLD = 200;

function cloneSegment(s: AnsiSegment): AnsiSegment {
  return {
    text: s.text,
    fg: s.fg,
    bg: s.bg,
    bold: s.bold,
    italic: s.italic,
    underline: s.underline,
  };
}

function mergeSegments(segs: AnsiSegment[]): AnsiSegment[] {
  if (segs.length <= 1) {
    return segs;
  }
  const first = segs[0];
  if (!first) {
    return segs;
  }
  const merged: AnsiSegment[] = [];
  let cur = cloneSegment(first);
  for (let i = 1; i < segs.length; i++) {
    const s = segs[i];
    if (!s) {
      continue;
    }
    if (
      cur.fg === s.fg
      && cur.bg === s.bg
      && cur.bold === s.bold
      && cur.italic === s.italic
      && cur.underline === s.underline
    ) {
      cur.text += s.text;
    } else {
      merged.push(cur);
      cur = cloneSegment(s);
    }
  }
  merged.push(cur);
  return merged;
}

const segsCache = new Map<number, AnsiSegment[]>();
const metaCache = new Map<number, TraceLineMeta>();
const plainCache = new Map<number, string>();

const plainLowerCache = new Map<number, string>();

const timeCache = new Map<number, { sig: string; value: string }>();

function clearLineCaches() {
  segsCache.clear();
  metaCache.clear();
  plainCache.clear();
  plainLowerCache.clear();
  timeCache.clear();
}

interface HighlightedSegment extends AnsiSegment {
  highlight: boolean;
}

const activeNeedle = computed(() => {
  const searchNeedle = searchText.value.trim();
  return searchNeedle || textFilterTrimmed.value || "";
});

function highlightSegments(segs: AnsiSegment[], needle: string): HighlightedSegment[] {
  if (!needle) {
    return segs.map(s => ({ ...s, highlight: false }));
  }
  const lower = needle.toLowerCase();
  const out: HighlightedSegment[] = [];
  for (const seg of segs) {
    const text = seg.text;
    const lowerText = text.toLowerCase();
    let last = 0;
    let idx = lowerText.indexOf(lower, last);
    while (idx >= 0) {
      if (idx > last) {
        out.push({ ...seg, text: text.slice(last, idx), highlight: false });
      }
      out.push({ ...seg, text: text.slice(idx, idx + needle.length), highlight: true });
      last = idx + needle.length;
      idx = lowerText.indexOf(lower, last);
    }
    if (last < text.length) {
      out.push({ ...seg, text: text.slice(last), highlight: false });
    }
  }
  return out;
}

let allRowsSnap: { rev: number; len: number; value: { key: number; line: TraceLine }[] } | null = null;

function allRows(): { key: number; line: TraceLine }[] {
  const cur = allRowsSnap;
  if (cur && cur.rev === rev.value) {
    return cur.value;
  }
  let out: { key: number; line: TraceLine }[];
  if (cur && change.value === "none") {
    out = cur.value;
  } else if (cur && change.value === "append" && lines.value.length > cur.len) {
    out = cur.value.slice();
    lines.value.slice(cur.len).forEach((l, j) => {
      out.push({ key: anchor.value + cur.len + j, line: l });
    });
  } else {
    clearLineCaches();
    out = lines.value.map((l, i) => ({ key: anchor.value + i, line: l }));
  }
  allRowsSnap = { rev: rev.value, len: lines.value.length, value: out };
  return out;
}

let filterSnap: { rev: number; f: string; len: number; value: { key: number; line: TraceLine }[] } | null = null;

function filteredRows(f: "O" | "E" | "I"): { key: number; line: TraceLine }[] {
  const cur = filterSnap;
  if (cur && cur.rev === rev.value && cur.f === f) {
    return cur.value;
  }
  let out: { key: number; line: TraceLine }[];
  if (cur && change.value === "none" && cur.f === f) {
    out = cur.value;
  } else if (cur && change.value === "append" && lines.value.length > cur.len && cur.f === f) {
    out = cur.value.slice();
    lines.value.slice(cur.len).forEach((l, j) => {
      const row = { key: anchor.value + cur.len + j, line: l };
      if (metaOf(row).channel === f) {
        out.push(row);
      }
    });
  } else {
    clearLineCaches();
    out = [];
    lines.value.forEach((l, i) => {
      const key = anchor.value + i;
      const row = { key, line: l };
      if (metaOf(row).channel === f) {
        out.push(row);
      }
    });
  }
  filterSnap = { rev: rev.value, f, len: lines.value.length, value: out };
  return out;
}

const rows = computed(() => {
  const f = channelFilter.value;
  let base = f === "all" ? allRows() : filteredRows(f);
  const tf = textFilterTrimmed.value;
  if (tf) {
    const nl = tf.toLowerCase();
    base = base.filter(r => lowerTextOf(r.key - anchor.value, r.line).includes(nl));
  }
  return base;
});

function pruneCaches() {
  const minKey = anchor.value;
  const maxKey = anchor.value + lines.value.length - 1;
  // Iterate every cache: a row read through metaOf() need not have a segsCache entry, so using that map as the
  // index would keep its meta forever.
  for (const cache of [segsCache, metaCache, plainCache, plainLowerCache, timeCache]) {
    for (const key of cache.keys()) {
      if (key < minKey || key > maxKey) {
        cache.delete(key);
      }
    }
  }
}

function metaOf(row: { key: number; line: TraceLine }): TraceLineMeta {
  let meta = metaCache.get(row.key);
  if (!meta) {
    meta = parseTraceLine(row.line.text);
    metaCache.set(row.key, meta);
  }
  return meta;
}

function plainTextOf(index: number, line: TraceLine): string {
  const key = anchor.value + index;
  const cached = plainCache.get(key);
  if (cached != null) {
    return cached;
  }
  const text = segsOf({ key, line })
    .map(segment => segment.text)
    .join("");
  plainCache.set(key, text);
  return text;
}

function lowerTextOf(index: number, line: TraceLine): string {
  const key = anchor.value + index;
  const cached = plainLowerCache.get(key);
  if (cached != null) {
    return cached;
  }
  const text = plainTextOf(index, line).toLowerCase();
  plainLowerCache.set(key, text);
  return text;
}

function segsOf(row: { key: number; line: TraceLine }): AnsiSegment[] {
  let segs = segsCache.get(row.key);
  if (!segs) {
    segs = mergeSegments(parseAnsi(metaOf(row).content));
    segsCache.set(row.key, segs);
  }
  return segs;
}

const timeCacheSig = computed(() => `${timePrecision.value}|${timeZone.value}|${timeShowDate.value ? 1 : 0}`);

function timeTextOf(row: { key: number; line: TraceLine }): string {
  const t = metaOf(row).time;
  if (!t) {
    return "";
  }
  const sig = timeCacheSig.value;
  let hit = timeCache.get(row.key);
  if (!hit || hit.sig !== sig) {
    hit = {
      sig,
      value: formatTraceTime(t, { precision: timePrecision.value, zone: timeZone.value, showDate: timeShowDate.value }),
    };
    timeCache.set(row.key, hit);
  }
  return hit.value;
}

const PEEK_DELAY_MS = 160;
const PEEK_GAP = 6;
const PEEK_INSET = 8;
const PEEK_MAX_WIDTH = 860;
const PEEK_MAX_HEIGHT = 360;
const PEEK_MIN_HEIGHT = 44;

interface LinePeek {
  key: number;
  time: string;
  text: string;
  /** `above` hangs the panel off `bottom`, `below` off `top`; `offset` already includes the gap. */
  above: boolean;
  offset: number;
  left: number;
  width: number;
  maxHeight: number;
}

const bodyWrapRef = ref<HTMLElement | null>(null);
const peek = ref<LinePeek | null>(null);
let peekTimer: number | null = null;

function hidePeek(): void {
  if (peekTimer != null) {
    clearTimeout(peekTimer);
    peekTimer = null;
  }
  peek.value = null;
}

/** Only clipped lines need it: a wrapped or short line is already readable in place. */
function peekTextOf(row: { key: number; line: TraceLine }): string | null {
  if (wrap.value || metaOf(row).content.length <= PEEK_LINE_THRESHOLD) {
    return null;
  }
  return plainTextOf(row.key - anchor.value, row.line);
}

/**
 * The panel is inert (`pointer-events: none`), so it may sit over the log: a click there still reaches the row and
 * starts a selection. It is capped to the room on its side, so it can never be clipped by the viewer's own edge.
 */
function showPeek(rowEl: HTMLElement, row: { key: number; line: TraceLine }): void {
  const host = bodyWrapRef.value;
  const text = peekTextOf(row);
  if (!host || text == null || !rowEl.isConnected) {
    return;
  }
  const hostRect = host.getBoundingClientRect();
  const rowRect = rowEl.getBoundingClientRect();
  const above = rowRect.top - hostRect.top > hostRect.bottom - rowRect.bottom;
  const room = above ? rowRect.top - hostRect.top : hostRect.bottom - rowRect.bottom;
  peek.value = {
    key: row.key,
    time: timeTextOf(row),
    text,
    above,
    offset: (above ? hostRect.bottom - rowRect.top : rowRect.bottom - hostRect.top) + PEEK_GAP,
    left: PEEK_INSET,
    width: Math.min(hostRect.width - PEEK_INSET * 2, PEEK_MAX_WIDTH),
    maxHeight: Math.max(PEEK_MIN_HEIGHT, Math.min(room - PEEK_GAP, PEEK_MAX_HEIGHT)),
  };
}

function onRowPointerOver(e: PointerEvent): void {
  // A touch tap fires `pointerover` with no matching `pointerleave`: the panel would stay up until the next scroll.
  if (e.pointerType !== "mouse" || dragSelecting) {
    return;
  }
  const rowEl = e.target instanceof Element ? e.target.closest<HTMLElement>(".libci-trace-log-viewer__row") : null;
  if (!rowEl) {
    return;
  }
  const key = Number(rowEl.dataset.key);
  if (peek.value?.key === key) {
    return;
  }
  hidePeek();
  const row = rows.value.find(r => r.key === key);
  if (!row || peekTextOf(row) == null) {
    return;
  }
  peekTimer = window.setTimeout(() => {
    peekTimer = null;
    showPeek(rowEl, row);
  }, PEEK_DELAY_MS);
}

const peekStyle = computed(() => {
  const p = peek.value;
  if (!p) {
    return undefined;
  }
  return {
    left: `${p.left}px`,
    top: p.above ? "auto" : `${p.offset}px`,
    bottom: p.above ? `${p.offset}px` : "auto",
    width: `${p.width}px`,
    maxHeight: `${p.maxHeight}px`,
  };
});

/** naive's VirtualList adds the viewport/content getters on top of the vueuc instance type it re-exports. */
type ListInst = VirtualListInst & {
  getScrollContainer?: () => HTMLElement | null | undefined;
  getScrollContent?: () => HTMLElement | null | undefined;
};

const virtualRef = ref<ListInst | null>(null);

let lastScrollTop = 0;
let scrollRaf = 0;

const edgeHint = ref<{ position: "top" | "bottom"; text: string } | null>(null);
let edgeHintTimer: number | null = null;

const PULL_MAX_DISTANCE = 48;

const PULL_SPRING_MS = 260;

const PULL_SPRING = `transform ${PULL_SPRING_MS}ms cubic-bezier(.34, 1.3, .64, 1)`;

const PULL_SETTLE_MS = 120;

const LOAD_TRIGGER_OFFSET = 32;

let scrollEl: HTMLElement | null = null;

/**
 * One gesture at a time. The offset, its edge and the origin scroll position exist only while dragging, so an idle
 * viewer cannot carry a stale offset and a request already in flight cannot be dragged.
 */
type PullGesture =
  | { kind: "idle" }
  | { kind: "dragging"; dir: "top" | "bottom"; distance: number; scrollTop: number; armed: boolean }
  | { kind: "loading" };

const pull = ref<PullGesture>({ kind: "idle" });

/** `armed` is the arrow's promise: the top edge has an earlier page behind it. */
const pullArmed = computed(() => pull.value.kind === "dragging" && pull.value.armed);
/** Only a gesture-triggered request parks here: a pager-button load leaves the top edge idle. */
const pullBusy = computed(() => pull.value.kind === "loading");

/** Target position of an in-flight re-commit nudge, so its own scroll events are not mistaken for user scrolling. */
let recommitTarget: number | null = null;
let pullSpringTimer: number | null = null;
let pullSettleTimer: number | null = null;

/** The listener must follow a re-created viewport element, or the pull gesture goes dead. */
function bindWheelTo(el: HTMLElement): void {
  if (scrollEl === el) {
    return;
  }
  releaseWheel();
  scrollEl = el;
  el.addEventListener("wheel", onWheel, { passive: false });
}

/**
 * The list only exists once lines arrive, and a log short enough never to scroll emits no scroll event at all - binding
 * solely from `onScroll` therefore leaves the gesture dead on exactly the logs where the rubber band is all there is.
 */
function ensureWheelBinding(): void {
  if (scrollEl?.isConnected) {
    return;
  }
  const el = virtualRef.value?.getScrollContainer?.() ?? null;
  if (el) {
    bindWheelTo(el);
  }
}

/** Drops the whole gesture: `idle` carries none of the fields, so the reset cannot leave one behind. */
function resetPull(): void {
  clearPullOffset();
  clearSettleTimer();
  pull.value = { kind: "idle" };
}

function releaseWheel(): void {
  if (scrollEl) {
    scrollEl.removeEventListener("wheel", onWheel);
    scrollEl = null;
  }
  resetPull();
}

/** The one teardown: `releaseWheel` already retires the gesture, its timers and the painted offset. */
onBeforeUnmount(() => {
  sourceSeq += 1;
  dispose();
  releaseWheel();
  stopAutoScroll();
  if (scrollRaf) {
    cancelAnimationFrame(scrollRaf);
    scrollRaf = 0;
  }
  if (edgeHintTimer != null) {
    clearTimeout(edgeHintTimer);
    edgeHintTimer = null;
  }
  if (freshTimer != null) {
    clearTimeout(freshTimer);
    freshTimer = null;
  }
  hidePeek();
  document.removeEventListener("pointermove", onDragPointerMove);
  document.removeEventListener("pointerup", endRowSelection);
  document.removeEventListener("pointercancel", endRowSelection);
  document.removeEventListener("copy", onCopySelected);
  window.removeEventListener("blur", endRowSelection);
});

/**
 * The selection is ours, not the browser's: the virtual list unmounts rows while the user drags, and a DOM selection
 * re-anchors to whichever row happens to be on top. A key range survives re-windowing, appends and trims.
 */
const selAnchor = ref<number | null>(null);
const selFocus = ref<number | null>(null);
const selFrom = computed<number | null>(() => {
  const a = selAnchor.value;
  const f = selFocus.value;
  return a == null || f == null ? null : Math.min(a, f);
});
const selTo = computed<number | null>(() => {
  const a = selAnchor.value;
  const f = selFocus.value;
  return a == null || f == null ? null : Math.max(a, f);
});

const AUTOSCROLL_EDGE = 26;
const AUTOSCROLL_MAX_STEP = 24;

let dragSelecting = false;
let dragPoint = { x: 0, y: 0 };
let autoScrollRaf = 0;
let autoScrollStep = 0;

function listEl(): HTMLElement | null {
  return scrollEl ?? virtualRef.value?.getScrollContainer?.() ?? null;
}

function rowKeyOf(target: EventTarget | null): number | null {
  const row = target instanceof Element ? target.closest<HTMLElement>(".libci-trace-log-viewer__row") : null;
  const key = row ? Number(row.dataset.key) : Number.NaN;
  return Number.isFinite(key) ? key : null;
}

function isRowSelected(key: number): boolean {
  const from = selFrom.value;
  const to = selTo.value;
  return from != null && to != null && key >= from && key <= to;
}

function clearRowSelection(): void {
  selAnchor.value = null;
  selFocus.value = null;
}

/** Past either edge the pointer still drags towards a line: the nearest rendered one. */
function keyAtPoint(x: number, y: number): number | null {
  const hit = rowKeyOf(document.elementFromPoint(x, y));
  if (hit != null) {
    return hit;
  }
  const el = listEl();
  const rows = el?.querySelectorAll<HTMLElement>(".libci-trace-log-viewer__row");
  if (!el || !rows || rows.length === 0) {
    return null;
  }
  const rect = el.getBoundingClientRect();
  const edge = y <= rect.top ? rows[0] : y >= rect.bottom ? rows[rows.length - 1] : undefined;
  const key = edge ? Number(edge.dataset.key) : Number.NaN;
  return Number.isFinite(key) ? key : null;
}

/** Speed grows with how far past the edge the pointer is, so a resting pointer keeps extending the range. */
function autoScrollStepAt(y: number): number {
  const rect = listEl()?.getBoundingClientRect();
  if (!rect) {
    return 0;
  }
  if (y < rect.top + AUTOSCROLL_EDGE) {
    return -Math.min(AUTOSCROLL_MAX_STEP, AUTOSCROLL_EDGE - (y - rect.top));
  }
  if (y > rect.bottom - AUTOSCROLL_EDGE) {
    return Math.min(AUTOSCROLL_MAX_STEP, y - (rect.bottom - AUTOSCROLL_EDGE));
  }
  return 0;
}

function stopAutoScroll(): void {
  if (autoScrollRaf) {
    cancelAnimationFrame(autoScrollRaf);
    autoScrollRaf = 0;
  }
  autoScrollStep = 0;
}

function autoScrollTick(): void {
  autoScrollRaf = 0;
  const el = listEl();
  if (!dragSelecting || !el || autoScrollStep === 0) {
    return;
  }
  const before = el.scrollTop;
  el.scrollTop = before + autoScrollStep;
  if (el.scrollTop === before) {
    autoScrollStep = 0;
    return;
  }
  const key = keyAtPoint(dragPoint.x, dragPoint.y);
  if (key != null) {
    selFocus.value = key;
  }
  autoScrollStep = autoScrollStepAt(dragPoint.y);
  if (autoScrollStep !== 0) {
    autoScrollRaf = requestAnimationFrame(autoScrollTick);
  }
}

function syncAutoScroll(): void {
  autoScrollStep = autoScrollStepAt(dragPoint.y);
  if (autoScrollStep !== 0 && !autoScrollRaf) {
    autoScrollRaf = requestAnimationFrame(autoScrollTick);
  }
}

function startRowSelection(e: PointerEvent): void {
  // Touch drags are scroll gestures, not selections.
  if (e.button !== 0 || e.pointerType === "touch") {
    return;
  }
  const el = listEl();
  // Scrollbar rails are siblings of the viewport: dragging them must keep working.
  if (!el || !(e.target instanceof Node) || !el.contains(e.target)) {
    return;
  }
  hidePeek();
  const key = rowKeyOf(e.target);
  if (key == null) {
    clearRowSelection();
    return;
  }
  // Without this the browser starts its own text selection under the press and both selections fight.
  e.preventDefault();
  dragSelecting = true;
  dragPoint = { x: e.clientX, y: e.clientY };
  if (e.shiftKey && selAnchor.value != null) {
    selFocus.value = key;
  } else {
    selAnchor.value = key;
    selFocus.value = key;
  }
  syncAutoScroll();
}

function onDragPointerMove(e: PointerEvent): void {
  if (!dragSelecting) {
    return;
  }
  dragPoint = { x: e.clientX, y: e.clientY };
  const key = keyAtPoint(e.clientX, e.clientY);
  if (key != null && key !== selFocus.value) {
    // Extending the range by hand is the user taking over: the tail must stop following.
    selFocus.value = key;
    stickToBottom.value = false;
  }
  syncAutoScroll();
}

function endRowSelection(): void {
  dragSelecting = false;
  stopAutoScroll();
}

/**
 * Rows are not text-selectable, so a copy under a live row selection has to come from the range rather than from the
 * browser. A real text selection elsewhere (another panel, an input) still wins.
 */
function onCopySelected(e: ClipboardEvent): void {
  const from = selFrom.value;
  const to = selTo.value;
  if (from == null || to == null || e.clipboardData == null) {
    return;
  }
  const target = e.target;
  if (target instanceof HTMLElement && (target.isContentEditable || target.closest("input, textarea") != null)) {
    return;
  }
  const native = document.getSelection();
  if (native && !native.isCollapsed && native.toString().trim() !== "") {
    return;
  }
  const text = rows.value
    .filter(r => r.key >= from && r.key <= to)
    .map(r => {
      const time = timeTextOf(r);
      const body = plainTextOf(r.key - anchor.value, r.line);
      return time ? `${time} ${body}` : body;
    })
    .join("\n");
  if (text === "") {
    return;
  }
  e.preventDefault();
  e.clipboardData.setData("text/plain", text);
}

onMounted(() => {
  document.addEventListener("pointermove", onDragPointerMove);
  document.addEventListener("pointerup", endRowSelection);
  document.addEventListener("pointercancel", endRowSelection);
  document.addEventListener("copy", onCopySelected);
  window.addEventListener("blur", endRowSelection);
  void nextTick(ensureWheelBinding);
});

function isNearBottom(el: HTMLElement): boolean {
  return el.scrollHeight - el.scrollTop - el.clientHeight < STICK_THRESHOLD;
}

/** Throttled, or a programmatic scroll flips the flag mid-animation. */
function syncStickToBottom(nearBottom: boolean): void {
  if (nearBottom === stickToBottom.value) {
    return;
  }
  const now = Date.now();
  if (now - stickCheckTime > 200 || nearBottom) {
    stickCheckTime = now;
    stickToBottom.value = nearBottom;
  }
}

function reportEdges(el: HTMLElement, nearBottom: boolean): void {
  if (el.scrollTop <= 0 && before.value == null && !loading.value) {
    showEdgeHint("top", t("cmp.traceLogViewer.reachedTop"));
  } else if (nearBottom && finished.value) {
    showEdgeHint("bottom", t("cmp.traceLogViewer.reachedBottom"));
  }
}

function onScroll(e: Event): void {
  const el = e.target as HTMLElement | null;
  if (!el) {
    return;
  }
  bindWheelTo(el);
  hidePeek();
  lastScrollTop = el.scrollTop;
  // A drag scrolls the viewport on purpose (edge auto-scroll): no edge hint, no follow re-evaluation.
  if (dragSelecting) {
    return;
  }
  // Our own re-commit nudge: the position is unchanged, so it must not flash an edge hint or re-evaluate following.
  if (recommitTarget != null && Math.abs(el.scrollTop - recommitTarget) <= 1) {
    recommitTarget = null;
    return;
  }
  if (scrollRaf) {
    return;
  }
  scrollRaf = requestAnimationFrame(() => {
    scrollRaf = 0;
    const nearBottom = isNearBottom(el);
    syncStickToBottom(nearBottom);
    reportEdges(el, nearBottom);
  });
}

function pullTarget(): HTMLElement | null {
  return virtualRef.value?.getScrollContent?.() ?? null;
}

function applyPullOffset(): void {
  const el = pullTarget();
  const gesture = pull.value;
  if (!el || gesture.kind !== "dragging") {
    return;
  }
  const offset = gesture.dir === "bottom" ? -gesture.distance : gesture.distance;
  el.style.transition = "none";
  el.style.transform = gesture.distance > 0 ? `translateY(${offset}px)` : "";
}

function cancelPullSpring(): void {
  if (pullSpringTimer != null) {
    clearTimeout(pullSpringTimer);
    pullSpringTimer = null;
  }
}

/** Clears both properties: leaving an inline `transition` behind makes every later transform animate. */
function clearPullOffset(): void {
  cancelPullSpring();
  const el = pullTarget();
  if (!el) {
    return;
  }
  el.style.transition = "";
  el.style.transform = "";
}

/**
 * Both steps are required: drop the inline displacement, then re-commit the viewport, or input still maps to the moved
 * layer and a press selects the wrong lines.
 */
function retirePullOffset(): void {
  clearPullOffset();
  recommitScroll();
}

/**
 * Both properties are dropped once the release lands; a later tracking pull must follow the wheel, not animate.
 */
function springPullOffset(): void {
  const el = pullTarget();
  if (!el) {
    return;
  }
  el.style.transition = PULL_SPRING;
  el.style.transform = "translateY(0)";
  cancelPullSpring();
  pullSpringTimer = window.setTimeout(() => {
    pullSpringTimer = null;
    retirePullOffset();
  }, PULL_SPRING_MS + 40);
}

/**
 * A real scroll assignment on the viewport re-syncs a scroller whose input mapping went stale. The position must not
 * change: nudge by one pixel and restore it in the same task.
 */
function recommitScroll(target?: number): void {
  const el = scrollEl;
  if (!el) {
    return;
  }
  const top = target ?? el.scrollTop;
  el.scrollTop = top;
  const max = el.scrollHeight - el.clientHeight;
  if (max <= 0) {
    return;
  }
  recommitTarget = top;
  el.scrollTop = top < max ? Math.min(top + 1, max) : Math.max(top - 1, 0);
  el.scrollTop = top;
}

/** Drops the settle timer: the request outlives the wheel, so the spinner state is left alone here. */
function clearSettleTimer(): void {
  if (pullSettleTimer != null) {
    clearTimeout(pullSettleTimer);
    pullSettleTimer = null;
  }
}

/**
 * Retires the painted offset. The transformed rows extend the scrollable overflow, so a stray scroll during the pull
 * could stick: put the viewport back where the gesture started, which is also the re-commit that repairs the mapping.
 */
function dropPullOffset(): void {
  const gesture = pull.value;
  if (gesture.kind !== "dragging") {
    clearPullOffset();
    return;
  }
  const wasPulled = gesture.distance > 0.5;
  pull.value = { kind: "idle" };
  recommitScroll(gesture.scrollTop);
  if (wasPulled) {
    springPullOffset();
  } else {
    clearPullOffset();
  }
}

function finishPull(): void {
  clearSettleTimer();
  dropPullOffset();
  if (pull.value.kind !== "loading") {
    pull.value = { kind: "idle" };
  }
}

function schedulePullSettle(): void {
  if (pullSettleTimer != null) {
    clearTimeout(pullSettleTimer);
  }
  pullSettleTimer = window.setTimeout(() => {
    pullSettleTimer = null;
    const gesture = pull.value;
    if (gesture.kind !== "dragging") {
      return;
    }
    if (
      gesture.dir === "top"
      && before.value != null
      && gesture.distance >= LOAD_TRIGGER_OFFSET
      && triggerPullLoadOlder()
    ) {
      return;
    }
    finishPull();
  }, PULL_SETTLE_MS);
}

function triggerPullLoadOlder(): boolean {
  if (live.value || pull.value.kind === "loading" || before.value == null || loading.value) {
    return false;
  }
  // Retire the offset first so the release still springs back, then park in `loading` until the request settles.
  dropPullOffset();
  pull.value = { kind: "loading" };
  clearSettleTimer();
  void loadOlder();
  return true;
}

function onWheel(e: WheelEvent): void {
  const el = scrollEl;
  if (!el || dragSelecting || e.deltaY === 0) {
    return;
  }
  // The pull moves the rows by transform, without a scroll event to take the preview down.
  hidePeek();
  // A live stream appends at the tail: an earlier page pulled mid-stream would race those appends into the buffer.
  if (live.value) {
    if (pull.value.kind === "dragging") {
      finishPull();
    }
    return;
  }
  const up = e.deltaY < 0;
  const gesture = pull.value;
  // A request in flight owns the top edge: taking the wheel over would promise a load that cannot start.
  if (gesture.kind === "loading") {
    return;
  }

  if (gesture.kind === "idle") {
    // Both edges rubber-band, but only the top one has anything beyond it to fetch.
    const fromTop = up && el.scrollTop <= 0;
    const fromBottom = !up && finished.value && el.scrollTop + el.clientHeight >= el.scrollHeight - 1;
    if (!fromTop && !fromBottom) {
      return;
    }
    e.preventDefault();
    cancelPullSpring();
    // `armed` is what the arrow promises, so a fully loaded log gets the band without it.
    pull.value = {
      kind: "dragging",
      dir: fromTop ? "top" : "bottom",
      distance: 0,
      scrollTop: el.scrollTop,
      armed: fromTop && before.value != null,
    };
    schedulePullSettle();
    return;
  }

  e.preventDefault();
  const delta = Math.abs(e.deltaY);
  let distance: number;
  if (gesture.dir === "top" ? up : !up) {
    const stiffness = 1 + (gesture.distance / PULL_MAX_DISTANCE) * 2;
    distance = Math.min(gesture.distance + (delta ** 0.8 * 1.6) / stiffness, PULL_MAX_DISTANCE);
  } else {
    distance = Math.max(gesture.distance - delta, 0);
    if (distance <= 0.5) {
      finishPull();
      return;
    }
  }
  pull.value = { ...gesture, distance };
  applyPullOffset();
  schedulePullSettle();
}

let stickCheckTime = 0;

function showEdgeHint(position: "top" | "bottom", text: string) {
  if (edgeHint.value?.position === position && edgeHint.value.text === text) {
    return;
  }
  if (edgeHintTimer != null) {
    clearTimeout(edgeHintTimer);
  }
  edgeHint.value = { position, text };
  edgeHintTimer = window.setTimeout(() => {
    edgeHint.value = null;
    edgeHintTimer = null;
  }, 1600);
}

function scrollToBottomIfStick() {
  if (!stickToBottom.value || rows.value.length === 0 || dragSelecting) {
    return;
  }
  virtualRef.value?.scrollTo({ index: rows.value.length - 1, position: "bottom" });
}

const searchText = ref("");
const searchMatches = ref<number[]>([]);
const matchIndex = ref(-1);

const matchSet = computed(() => new Set(searchMatches.value));

function scanMatches() {
  const q = searchText.value.trim();
  if (!q) {
    searchMatches.value = [];
    matchIndex.value = -1;
    return;
  }
  const needle = q.toLowerCase();
  const out: number[] = [];
  for (const r of rows.value) {
    if (lowerTextOf(r.key - anchor.value, r.line).includes(needle)) {
      out.push(r.key);
    }
  }
  searchMatches.value = out;
  matchIndex.value = out.length > 0 ? 0 : -1;
}

watchDebounced(searchText, () => scanMatches(), { debounce: 200 });

watch([channelFilter, textFilter], () => scanMatches());

/** Re-scan after the window changes, keeping the user on the same match instead of jumping back to the first. */
function rescanMatchesPreservingCursor() {
  if (!searchText.value.trim() && !textFilterTrimmed.value) {
    return;
  }
  const currentKey = searchMatches.value[matchIndex.value];
  scanMatches();
  if (currentKey == null) {
    return;
  }
  const next = searchMatches.value.indexOf(currentKey);
  if (next >= 0) {
    matchIndex.value = next;
  }
}

function goToMatch(idx: number) {
  const key = searchMatches.value[idx];
  if (key == null) {
    return;
  }
  const index = rows.value.findIndex(r => r.key === key);
  if (index < 0) {
    // The matched row was trimmed out of the window: drop the stale entry instead of stepping onto a dead key.
    const next = searchMatches.value.filter(k => k !== key);
    searchMatches.value = next;
    matchIndex.value = next.length === 0 ? -1 : Math.min(idx, next.length - 1);
    return;
  }
  virtualRef.value?.scrollTo({ index, position: "top" });
}

function stepMatch(dir: 1 | -1) {
  const n = searchMatches.value.length;
  if (n === 0) {
    return;
  }
  matchIndex.value = (matchIndex.value + dir + n) % n;
}

function clearSearch() {
  searchText.value = "";
  searchMatches.value = [];
  matchIndex.value = -1;
}

const matchCountText = computed(() => {
  const n = searchMatches.value.length;
  if (n === 0) {
    return "";
  }
  return `${Math.min(matchIndex.value + 1, n)}/${n}`;
});

let prevStartLine = anchor.value;
watch(
  () => rev.value,
  () => {
    const kind = change.value;
    const newStart = anchor.value;
    nextTick(() => {
      ensureWheelBinding();
      const prevStart = prevStartLine;
      pruneCaches();
      rescanMatchesPreservingCursor();
      prevStartLine = newStart;
      // A drag owns the viewport: shifting it under the pointer would move the line the user is dragging towards.
      if (lines.value.length === 0) {
        clearState();
      } else if (!dragSelecting) {
        if (kind === "prepend") {
          if (!stickToBottom.value && virtualRef.value) {
            virtualRef.value.scrollTo({ top: lastScrollTop + (prevStart - newStart) * ITEM_SIZE });
          }
        } else if (kind === "trim") {
          if (!stickToBottom.value && virtualRef.value) {
            const logicalLine = prevStart + Math.floor(lastScrollTop / ITEM_SIZE);
            const idx = logicalLine - newStart;
            const clamped = Math.max(0, Math.min(idx, lines.value.length - 1));
            virtualRef.value.scrollTo({ index: clamped, position: "top" });
          } else {
            scrollToBottomIfStick();
          }
        } else if (kind === "append" || kind === "replace") {
          scrollToBottomIfStick();
        }
      }
    });
  },
);

watch(
  () => stickToBottom.value,
  v => {
    if (v) {
      nextTick(scrollToBottomIfStick);
    }
  },
);

watch(
  () => matchIndex.value,
  v => {
    if (v >= 0 && searchMatches.value.length > 0) {
      stickToBottom.value = false;
      goToMatch(v);
    }
  },
);

watch(searchVisible, v => {
  if (!v) {
    clearSearch();
  }
});

function eolOf(text: string): string {
  if (text.endsWith("\r\n")) {
    return "\r\n";
  }
  if (text.endsWith("\n") || text.endsWith("\r")) {
    return text.slice(-1);
  }
  return "";
}

// Keeps the ISO timestamp in UTC (not localized) and the original line terminator.
function downloadLog() {
  if (lines.value.length === 0) {
    return;
  }
  const text = lines.value
    .map((l, i) => {
      const row = { key: anchor.value + i, line: l };
      const meta = metaOf(row);
      const prefix = meta.time ? `${meta.time} ` : "";
      return `${prefix}${plainTextOf(i, l)}${eolOf(l.text)}`;
    })
    .join("");
  const name = props.logFileName.replace(/[^\w.-]+/g, "_");
  downloadBlob(new Blob([text], { type: "text/plain;charset=utf-8" }), `${name}.log`);
}

function clearState() {
  clearLineCaches();
  origAnchor.value = null;
  origLen.value = 0;
  prependBoundaryLine.value = null;
  allRowsSnap = null;
  filterSnap = null;
  channelFilter.value = "all";
  textFilter.value = "";
  searchVisible.value = false;
  clearSearch();
}

watch(
  () => props.source,
  () => start(),
  { immediate: true },
);
</script>

<template>
  <div class="libci-trace-log-viewer">
    <div v-if="interruption" class="libci-trace-log-viewer__interrupted" role="alert">
      <IconLucideAlertTriangle :size="14" />
      <span class="libci-trace-log-viewer__interrupted-text">
        {{ resolveErrorMessage(interruption.error.code, interruption.error.message) }}
      </span>
      <NButton v-if="interruption.source === 'older'" secondary size="tiny" @click="loadOlder()">
        {{ t("cmp.traceLogViewer.action.loadEarlier.label") }}
      </NButton>
      <NButton v-else secondary size="tiny" @click="reconnect">
        {{ t("cmp.traceLogViewer.action.reconnect.label") }}
      </NButton>
    </div>

    <div class="libci-trace-log-viewer__toolbar">
      <div class="libci-trace-log-viewer__ops">
        <NButton
          :class="{ 'libci-trace-log-viewer__toggle-on': searchVisible }"
          :title="t('cmp.traceLogViewer.action.searchToggle.label')"
          quaternary
          size="tiny"
          @click="toggleSearch"
        >
          <template #icon>
            <IconLucideSearch :size="14" />
          </template>
        </NButton>
        <NPopover :show-arrow="false" placement="bottom-end" trigger="click">
          <template #trigger>
            <NButton
              :class="{ 'libci-trace-log-viewer__toggle-on': textFilterTrimmed }"
              :title="t('cmp.traceLogViewer.action.textFilter.label')"
              quaternary
              size="tiny"
            >
              <template #icon>
                <IconLucideFilter :size="14" />
              </template>
            </NButton>
          </template>
          <div class="libci-trace-log-viewer__textfilter">
            <NInput
              v-model:value="textFilter"
              :placeholder="t('cmp.traceLogViewer.textFilterPlaceholder')"
              clearable
              size="small"
              @keydown.esc="textFilter = ''"
            />
          </div>
        </NPopover>
        <NButton
          :class="{ 'libci-trace-log-viewer__toggle-on': ansiOn }"
          :title="t('cmp.traceLogViewer.action.ansiToggle.label')"
          quaternary
          size="tiny"
          @click="ansiOn = !ansiOn"
        >
          <template #icon>
            <IconLucidePalette :size="14" />
          </template>
        </NButton>
        <NPopover :show-arrow="false" placement="bottom-end" trigger="click">
          <template #trigger>
            <NButton :title="t('cmp.traceLogViewer.action.timeOptions.label')" quaternary size="tiny">
              <template #icon>
                <IconLucideClock :size="14" />
              </template>
            </NButton>
          </template>
          <div class="libci-trace-log-viewer__timeopts">
            <NSpace :size="8" vertical>
              <div class="libci-trace-log-viewer__timeopt-row">
                <span class="libci-trace-log-viewer__timeopt-label">{{
                  t("cmp.traceLogViewer.option.precision.label")
                }}</span>
                <NRadioGroup
                  :value="timePrecision"
                  size="small"
                  @update:value="(v: TraceTimePrecision) => updateTimeOpts(v, timeZone, timeShowDate)"
                >
                  <NRadioButton value="s">
                    {{ t("cmp.traceLogViewer.option.seconds.label") }}
                  </NRadioButton>
                  <NRadioButton value="ms">
                    {{ t("cmp.traceLogViewer.option.milliseconds.label") }}
                  </NRadioButton>
                </NRadioGroup>
              </div>
              <div class="libci-trace-log-viewer__timeopt-row">
                <span class="libci-trace-log-viewer__timeopt-label">{{
                  t("cmp.traceLogViewer.option.timezone.label")
                }}</span>
                <NRadioGroup
                  :value="timeZone"
                  size="small"
                  @update:value="(v: TraceTimeZone) => updateTimeOpts(timePrecision, v, timeShowDate)"
                >
                  <NRadioButton value="local">
                    {{ t("cmp.traceLogViewer.option.local.label") }}
                  </NRadioButton>
                  <NRadioButton value="utc"> UTC</NRadioButton>
                </NRadioGroup>
              </div>
              <div class="libci-trace-log-viewer__timeopt-row">
                <NCheckbox
                  :checked="timeShowDate"
                  @update:checked="(v: boolean) => updateTimeOpts(timePrecision, timeZone, v)"
                >
                  {{ t("cmp.traceLogViewer.option.showDate.label") }}
                </NCheckbox>
              </div>
            </NSpace>
          </div>
        </NPopover>
        <NButton
          :class="{ 'libci-trace-log-viewer__toggle-on': wrap }"
          :title="t('cmp.traceLogViewer.action.wrapToggle.label')"
          quaternary
          size="tiny"
          @click="wrap = !wrap"
        >
          <template #icon>
            <IconLucideWrapText :size="14" />
          </template>
        </NButton>
        <NPopover :show-arrow="false" placement="bottom-end" trigger="click">
          <template #trigger>
            <NButton
              :class="{ 'libci-trace-log-viewer__toggle-on': channelFilter !== 'all' }"
              :title="t('cmp.traceLogViewer.action.channelFilter.label')"
              quaternary
              size="tiny"
            >
              <template #icon>
                <IconLucideListFilter :size="14" />
              </template>
            </NButton>
          </template>
          <div class="libci-trace-log-viewer__chanopts">
            <NSpace :size="4" vertical>
              <NButton
                :type="channelFilter === 'all' ? 'primary' : 'default'"
                block
                secondary
                size="small"
                @click="channelFilter = 'all'"
              >
                {{ t("cmp.traceLogViewer.option.allChannels.label") }}
              </NButton>
              <NButton
                :type="channelFilter === 'O' ? 'primary' : 'default'"
                block
                secondary
                size="small"
                @click="channelFilter = 'O'"
              >
                {{ t("cmp.traceLogViewer.option.stdout.label") }}
              </NButton>
              <NButton
                :type="channelFilter === 'E' ? 'primary' : 'default'"
                block
                secondary
                size="small"
                @click="channelFilter = 'E'"
              >
                {{ t("cmp.traceLogViewer.option.stderr.label") }}
              </NButton>
              <NButton
                :type="channelFilter === 'I' ? 'primary' : 'default'"
                block
                secondary
                size="small"
                @click="channelFilter = 'I'"
              >
                {{ t("cmp.traceLogViewer.option.internalEvents.label") }}
              </NButton>
            </NSpace>
          </div>
        </NPopover>
      </div>
      <div class="libci-trace-log-viewer__toolbar-right">
        <LoadingDots
          v-if="live"
          :aria-label="t('cmp.traceLogViewer.liveReceiving')"
          :size="14"
          class="libci-trace-log-viewer__live"
        />
        <span class="libci-trace-log-viewer__stat">{{ statText }}</span>
        <span class="libci-trace-log-viewer__toolbar-sep" />
        <NButton
          :aria-label="t('base.action.download.label')"
          :disabled="lines.length === 0"
          :title="t('base.action.download.label')"
          size="tiny"
          @click="downloadLog()"
        >
          <template #icon>
            <IconLucideDownload :size="14" />
          </template>
        </NButton>
      </div>
    </div>
    <div ref="bodyWrapRef" class="libci-trace-log-viewer__body-wrap">
      <div class="libci-trace-log-viewer__frame">
        <Transition name="libci-search">
          <div v-if="searchVisible" class="libci-trace-log-viewer__searchbar">
            <NInput
              v-model:value="searchText"
              :autofocus="searchVisible"
              :placeholder="t('cmp.traceLogViewer.searchPlaceholder')"
              class="libci-trace-log-viewer__search-input"
              clearable
              size="small"
              @keydown.enter="(e: KeyboardEvent) => stepMatch(e.shiftKey ? -1 : 1)"
            >
              <template #prefix>
                <IconLucideSearch :size="14" />
              </template>
            </NInput>
            <span v-if="matchCountText" class="libci-trace-log-viewer__count">{{ matchCountText }}</span>
            <div class="libci-trace-log-viewer__searchbtns">
              <NButton
                :aria-label="t('cmp.traceLogViewer.action.prevMatch.label')"
                :disabled="searchMatches.length === 0"
                :title="t('cmp.traceLogViewer.action.prevMatch.label')"
                quaternary
                size="tiny"
                @click="stepMatch(-1)"
              >
                <template #icon>
                  <IconLucideChevronUp :size="14" />
                </template>
              </NButton>
              <NButton
                :aria-label="t('cmp.traceLogViewer.action.nextMatch.label')"
                :disabled="searchMatches.length === 0"
                :title="t('cmp.traceLogViewer.action.nextMatch.label')"
                quaternary
                size="tiny"
                @click="stepMatch(1)"
              >
                <template #icon>
                  <IconLucideChevronDown :size="14" />
                </template>
              </NButton>
            </div>
            <NButton
              :title="t('cmp.traceLogViewer.action.closeSearch.label')"
              class="libci-trace-log-viewer__search-close"
              quaternary
              size="tiny"
              @click="searchVisible = false"
            >
              <template #icon>
                <IconLucideX :size="14" />
              </template>
            </NButton>
          </div>
        </Transition>
        <!-- Load earlier: the fallback button shows only while empty; with content, scrolling to the top triggers it -->
        <div v-if="hasOlder && lines.length === 0" class="libci-trace-log-viewer__pager">
          <NButton :aria-busy="loading || undefined" secondary size="small" @click="loadOlder()">
            <template v-if="loading" #icon>
              <LoadingDotsFade :size="14" />
            </template>
            {{ t("cmp.traceLogViewer.action.loadEarlier.label") }}
          </NButton>
        </div>
        <div v-if="lines.length === 0" class="libci-trace-log-viewer__empty">
          <WidgetState
            :kind="booting ? 'loading' : 'empty'"
            :message="t(booting ? 'cmp.traceLogViewer.loadingLogs' : 'cmp.traceLogViewer.emptyLogs')"
            center
          />
        </div>
        <template v-else>
          <NVirtualList
            ref="virtualRef"
            :ignore-item-resize="!wrap"
            :item-resizable="wrap"
            :item-size="ITEM_SIZE"
            :items="rows"
            class="libci-trace-log-viewer__scroll"
            @pointerdown="startRowSelection"
            @pointerleave="hidePeek"
            @pointerover="onRowPointerOver"
            @scroll="onScroll"
          >
            <template #default="{ item }">
              <div
                :class="{
                  'libci-trace-log-viewer__row--wrap': wrap,
                  'libci-trace-log-viewer__row--fresh': freshFromKey != null && item.key >= freshFromKey,
                  'libci-trace-log-viewer__match': matchSet.has(item.key),
                  'libci-trace-log-viewer__match--active': item.key === searchMatches[matchIndex],
                  'libci-trace-log-viewer__row--stderr': metaOf(item).channel === 'E',
                  'libci-trace-log-viewer__row--boundary-top': item.key === appendBoundaryKey,
                  'libci-trace-log-viewer__row--boundary-bottom': item.key === prependBoundaryKey,
                  'libci-trace-log-viewer__row--selected': isRowSelected(item.key),
                }"
                :data-key="item.key"
                class="libci-trace-log-viewer__row"
              >
                <span
                  v-if="item.key === appendBoundaryKey"
                  class="libci-trace-log-viewer__boundary-tag libci-trace-log-viewer__boundary-tag--top"
                  >{{ t("cmp.traceLogViewer.liveNewLines") }}</span
                >
                <span
                  v-else-if="item.key === prependBoundaryKey"
                  class="libci-trace-log-viewer__boundary-tag libci-trace-log-viewer__boundary-tag--bottom"
                  >{{ t("cmp.traceLogViewer.earlierLoaded") }}</span
                >
                <span class="libci-trace-log-viewer__ln">{{ item.key }}</span>
                <span v-if="timeTextOf(item)" class="libci-trace-log-viewer__time">{{ timeTextOf(item) }}</span>
                <code class="libci-trace-log-viewer__code">
                  <template v-if="ansiOn">
                    <span
                      v-for="(seg, si) in highlightSegments(segsOf(item), activeNeedle)"
                      :key="si"
                      :class="{ 'libci-trace-log-viewer__hl': seg.highlight }"
                      :style="{
                        color: seg.fg,
                        backgroundColor: seg.bg,
                        fontWeight: seg.bold ? 600 : undefined,
                        fontStyle: seg.italic ? 'italic' : undefined,
                        textDecoration: seg.underline ? 'underline' : undefined,
                      }"
                      >{{ seg.text }}</span
                    >
                  </template>
                  <template v-else>{{ plainTextOf(item.key - anchor, item.line) }}</template>
                </code>
              </div>
            </template>
          </NVirtualList>
        </template>
        <Transition name="libci-jump">
          <NButton
            v-if="!stickToBottom && rows.length > 0"
            class="libci-trace-log-viewer__jump"
            quaternary
            @click="goToLatest()"
          >
            {{ t("cmp.traceLogViewer.action.backToLatest.label") }}
          </NButton>
        </Transition>
        <!-- Live-receive indicator (SSE active): icon-only overlay that takes no layout space, so the
             pinned-bottom scroll area keeps a stable height -->
        <Transition name="libci-fade">
          <span
            v-if="live"
            :aria-label="t('cmp.traceLogViewer.liveReceiving')"
            class="libci-trace-log-viewer__live-indicator"
          >
            <LoadingDots :size="16" />
          </span>
        </Transition>
        <Transition name="libci-fade">
          <span
            v-if="pullArmed || pullBusy"
            :aria-label="t('cmp.traceLogViewer.pullEarlier')"
            class="libci-trace-log-viewer__pull-indicator"
          >
            <LoadingDots v-if="pullBusy" :size="18" />
            <svg v-else class="libci-trace-log-viewer__pull-arrow" height="18" viewBox="0 0 24 24" width="18">
              <path
                d="M12 5v14M6 13l6 6 6-6"
                fill="none"
                stroke-linecap="round"
                stroke-linejoin="round"
                stroke-width="2.4"
              />
            </svg>
          </span>
        </Transition>
        <Transition name="libci-edge">
          <div v-if="edgeHint" :class="`is-${edgeHint.position}`" class="libci-trace-log-viewer__edge-hint">
            <span class="libci-trace-log-viewer__edge-icon">
              <svg height="13" viewBox="0 0 24 24" width="13">
                <path
                  d="M5 12.5l4.5 4.5L19 7.5"
                  fill="none"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  stroke-width="2.6"
                />
              </svg>
            </span>
            <span>{{ edgeHint.text }}</span>
          </div>
        </Transition>
      </div>
      <Transition name="libci-fade">
        <div v-if="peek" :style="peekStyle" aria-hidden="true" class="libci-trace-log-viewer__peek">
          <div class="libci-trace-log-viewer__peek-head">
            <span>#{{ peek.key }}</span>
            <span v-if="peek.time">{{ peek.time }}</span>
          </div>
          <pre class="libci-trace-log-viewer__peek-text">{{ peek.text }}</pre>
        </div>
      </Transition>
    </div>
  </div>
</template>

<style scoped>
.libci-trace-log-viewer {
  --libci-trace-mono:
    ui-monospace, "SFMono-Regular", "SF Mono", "Menlo", "Consolas", "Liberation Mono", "Courier New", monospace;

  color-scheme: light dark;
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}

.libci-trace-log-viewer__interrupted {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  margin-bottom: var(--space-sm);
  padding: var(--space-sm) var(--space-md);
  border: 1px solid var(--libci-color-danger);
  border-radius: var(--radius-md);
  background: var(--libci-color-danger-bg);
  color: var(--libci-color-danger);
  font-size: var(--text-md);
}

.libci-trace-log-viewer__interrupted-text {
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
}

.libci-trace-log-viewer__toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-md);
  padding: var(--space-xs) var(--space-md) var(--space-xs) var(--space-sm);
  flex: none;
  border-bottom: 1px solid var(--libci-color-border);
}

.libci-trace-log-viewer__stat {
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
  font-variant-numeric: tabular-nums;
  user-select: none;
}

.libci-trace-log-viewer__ops {
  display: flex;
  align-items: center;
  gap: var(--space-xs);
}

.libci-trace-log-viewer__toolbar-right {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  flex-shrink: 0;
}

.libci-trace-log-viewer__toolbar-sep {
  width: 1px;
  height: 16px;
  background: var(--libci-color-border);
}

.libci-trace-log-viewer__live {
  flex-shrink: 0;
  color: var(--libci-color-primary);
}

/* NButton's root inherits this scope id, hence no :deep. */
.libci-trace-log-viewer__ops .libci-trace-log-viewer__toggle-on {
  color: var(--libci-color-primary);
}

.libci-trace-log-viewer__body-wrap {
  position: relative;
  flex: 1;
  min-height: 0;
}

.libci-trace-log-viewer__frame {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  background: var(--libci-color-surface-bg);
}

.libci-trace-log-viewer__scroll {
  flex: 1;
  min-height: 0;
  overflow-x: auto;
}

.libci-trace-log-viewer__scroll::-webkit-scrollbar {
  height: 8px;
  width: 8px;
}

.libci-trace-log-viewer__scroll::-webkit-scrollbar-thumb {
  background: var(--libci-color-border);
  border-radius: var(--radius-md);
}

.libci-trace-log-viewer__scroll::-webkit-scrollbar-thumb:hover {
  background: var(--libci-color-text-secondary);
}

.libci-trace-log-viewer__scroll::-webkit-scrollbar-corner {
  background: transparent;
}

.libci-trace-log-viewer__empty {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--space-sm);
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-base);
}

.libci-trace-log-viewer__pager {
  padding: var(--space-6) var(--space-md);
  text-align: center;
  flex: none;
}

.libci-trace-log-viewer__pull-indicator {
  position: absolute;
  left: 50%;
  top: var(--space-md);
  transform: translateX(-50%);
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  border-radius: 50%;
  background: color-mix(in srgb, var(--libci-color-bg-elevated) 92%, transparent);
  border: 1px solid var(--libci-color-border);
  box-shadow: var(--libci-color-shadow-sm);
  color: var(--libci-color-primary);
  pointer-events: none;
  z-index: 3;
}

.libci-trace-log-viewer__pull-arrow {
  color: var(--libci-color-text-secondary);
}

.libci-trace-log-viewer__pull-arrow path {
  stroke: currentcolor;
}

.libci-trace-log-viewer__row {
  display: flex;
  gap: 0;
  font-family: var(--libci-trace-mono);
  font-size: var(--text-sm);
  line-height: 20px;
  height: 20px;
  white-space: pre;
  overflow: hidden;
  contain: layout style;
  position: relative;
  user-select: none;
}

.libci-trace-log-viewer__row--wrap {
  height: auto;
  min-height: 20px;
  line-height: 1.6;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.libci-trace-log-viewer__row.libci-trace-log-viewer__match {
  background: var(--libci-color-primary-soft);
}

.libci-trace-log-viewer__row.libci-trace-log-viewer__match--active {
  background: var(--libci-color-info-bg);
  outline: 1px solid var(--libci-color-info);
}

.libci-trace-log-viewer__ln {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  padding: 0 var(--space-sm);
  min-width: 4.5em;
  color: var(--libci-color-text-tertiary);
  user-select: none;
  font-size: var(--text-xs);
  background: color-mix(in srgb, var(--libci-color-text-primary) 4%, transparent);
  border-right: 1px solid var(--libci-color-border);
}

.libci-trace-log-viewer__time {
  flex: none;
  display: flex;
  align-items: center;
  padding: 0 var(--space-sm);
  color: var(--libci-color-text-secondary);
  white-space: pre;
  font-size: var(--text-xs);
  background: color-mix(in srgb, var(--libci-color-text-primary) 2%, transparent);
  border-right: 1px solid var(--libci-color-border);
}

.libci-trace-log-viewer__row--stderr {
  background: var(--libci-color-danger-soft);
  box-shadow: inset 3px 0 0 var(--libci-color-danger);
}

.libci-trace-log-viewer__row--boundary-top,
.libci-trace-log-viewer__row--boundary-bottom {
  background: color-mix(in srgb, var(--libci-color-primary) 8%, transparent);
  box-shadow: inset 2px 0 0 var(--libci-color-primary);
}

.libci-trace-log-viewer__row--boundary-top::before {
  content: "";
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  border-top: 2px dashed var(--libci-color-primary);
  z-index: 2;
  pointer-events: none;
}

.libci-trace-log-viewer__row--boundary-bottom::after {
  content: "";
  position: absolute;
  bottom: 0;
  left: 0;
  right: 0;
  border-bottom: 2px dashed var(--libci-color-primary);
  z-index: 2;
  pointer-events: none;
}

/* Hover tints through a background layer: swapping `background` would erase the stderr / match / boundary
   fills, and box-shadow already carries stderr's left bar and the fresh-flash. Untransitioned — the pointer
   rests while rows scroll beneath it, so a fade would smear across the rows it passes over. */
@media (hover: hover) {
  .libci-trace-log-viewer__row:hover {
    background-image: linear-gradient(
      color-mix(in srgb, var(--libci-color-text-primary) 7%, transparent),
      color-mix(in srgb, var(--libci-color-text-primary) 7%, transparent)
    );
  }

  /* The gutter tint must span the hovered row's column edge. */
  .libci-trace-log-viewer__row:hover .libci-trace-log-viewer__ln,
  .libci-trace-log-viewer__row:hover .libci-trace-log-viewer__time {
    color: var(--libci-color-text-primary);
    border-right-color: var(--libci-color-border-hover);
  }
}

/* A selected row must read over every semantic fill below it (stderr / match / boundary), so the tint is a layer of
   its own, and it is declared after the hover rules to win at equal specificity. */
.libci-trace-log-viewer__row.libci-trace-log-viewer__row--selected {
  background-image: linear-gradient(
    color-mix(in srgb, var(--libci-color-primary) 14%, transparent),
    color-mix(in srgb, var(--libci-color-primary) 14%, transparent)
  );
}

.libci-trace-log-viewer__row.libci-trace-log-viewer__row--selected .libci-trace-log-viewer__ln {
  color: var(--libci-color-primary);
}

.libci-trace-log-viewer__row.libci-trace-log-viewer__row--selected .libci-trace-log-viewer__ln,
.libci-trace-log-viewer__row.libci-trace-log-viewer__row--selected .libci-trace-log-viewer__time {
  border-right-color: var(--libci-color-primary);
}

/* Inset shadow, so stderr / boundary backgrounds stay intact. */
.libci-trace-log-viewer__row--fresh {
  animation: libci-trace-flash 1s ease;
}

@keyframes libci-trace-flash {
  from {
    box-shadow: inset 0 0 0 9999px color-mix(in srgb, var(--libci-color-primary) 14%, transparent);
  }

  to {
    box-shadow: inset 0 0 0 9999px transparent;
  }
}

.libci-trace-log-viewer__boundary-tag {
  z-index: 3;
  flex: none;
  display: inline-flex;
  align-items: center;
  height: 14px;
  padding: 0 var(--space-6);
  font-size: var(--text-10);
  line-height: 1;
  font-family: var(--font-sans);
  white-space: nowrap;
  color: var(--libci-color-on-fill);
  background: var(--libci-color-primary-fill);
  border-radius: var(--radius-sm);
  pointer-events: none;
}

.libci-trace-log-viewer__boundary-tag--top {
  position: absolute;
  top: 3px;
  left: calc(4.5em + var(--space-sm));
}

.libci-trace-log-viewer__boundary-tag--bottom {
  position: absolute;
  bottom: 3px;
  left: calc(4.5em + var(--space-sm));
}

.libci-trace-log-viewer__code {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  padding: 0 var(--space-sm);
  background: color-mix(in srgb, var(--libci-color-text-primary) 1%, transparent);
}

/* Inert, so a click on the preview still lands on the row and starts a selection drag. */
.libci-trace-log-viewer__peek {
  position: absolute;
  z-index: 3;
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding: var(--space-xs) var(--space-sm);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-md);
  background: var(--libci-color-bg-elevated);
  box-shadow: var(--libci-color-shadow-md);
  overflow: hidden;
  pointer-events: none;
}

.libci-trace-log-viewer__peek-head {
  flex: none;
  display: flex;
  align-items: baseline;
  gap: var(--space-sm);
  font-family: var(--libci-trace-mono);
  font-size: var(--text-xs);
  font-variant-numeric: tabular-nums;
  color: var(--libci-color-text-tertiary);
}

.libci-trace-log-viewer__peek-text {
  flex: 1;
  min-height: 0;
  margin: 0;
  overflow: hidden;
  font-family: var(--libci-trace-mono);
  font-size: var(--text-sm);
  line-height: 1.55;
  color: var(--libci-color-text-primary);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.libci-trace-log-viewer__jump {
  position: absolute;
  right: 16px;
  bottom: 16px;

  /* NButton has a fixed height: padding-sized buttons must reset it. */
  height: auto;
  padding: var(--space-xs) var(--space-md);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-pill);
  background: var(--libci-color-bg-elevated);
  color: var(--libci-color-text-primary);
  font-size: var(--text-sm);
  cursor: pointer;
  box-shadow: var(--libci-color-shadow-sm);
  transition:
    color 0.16s ease,
    border-color 0.16s ease,
    box-shadow 0.16s ease,
    transform 0.16s ease;
}

.libci-trace-log-viewer__jump:hover {
  color: var(--libci-color-primary);
  border-color: var(--libci-color-border-hover);
  box-shadow: var(--libci-color-shadow-sm);
  transform: translateY(-1px);
}

.libci-trace-log-viewer__jump:active {
  transform: translateY(0);
}

.libci-jump-enter-active,
.libci-jump-leave-active {
  transition:
    opacity var(--transition-base) ease,
    transform var(--transition-base) ease;
}

.libci-jump-enter-from,
.libci-jump-leave-to {
  opacity: 0;
  transform: translateY(6px);
}

.libci-trace-log-viewer__live-indicator {
  position: absolute;
  left: 50%;
  bottom: var(--space-10);
  transform: translateX(-50%);
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: color-mix(in srgb, var(--libci-color-bg) 88%, transparent);
  border: 1px solid var(--libci-color-border);
  pointer-events: none;
}

.libci-trace-log-viewer__live-indicator .libci-loading-dots {
  color: var(--libci-color-primary);
}

.libci-fade-enter-active,
.libci-fade-leave-active {
  transition: opacity var(--transition-base) ease;
}

.libci-fade-enter-from,
.libci-fade-leave-to {
  opacity: 0;
}

.libci-trace-log-viewer__edge-hint {
  position: absolute;
  left: 0;
  right: 0;
  margin: 0 auto;
  width: fit-content;
  z-index: 3;
  display: flex;
  align-items: center;
  gap: var(--space-6);
  padding: var(--space-6) var(--space-md);
  border-radius: var(--radius-pill);
  background: color-mix(in srgb, var(--libci-color-bg-elevated) 92%, transparent);
  border: 1px solid var(--libci-color-border);
  box-shadow: var(--libci-color-shadow-sm);
  font-size: var(--text-sm);
  color: var(--libci-color-text-secondary);
  pointer-events: none;
  white-space: nowrap;
}

.libci-trace-log-viewer__edge-hint.is-top {
  top: var(--space-10);
}

.libci-trace-log-viewer__edge-hint.is-bottom {
  bottom: var(--space-10);
}

.libci-trace-log-viewer__edge-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  border-radius: 50%;
  background: var(--libci-color-success-fill);
  color: var(--libci-color-on-fill);
  flex-shrink: 0;
}

.libci-trace-log-viewer__edge-icon svg {
  display: block;
}

.libci-trace-log-viewer__edge-icon path {
  stroke: currentcolor;
}

.libci-edge-enter-active {
  transition:
    opacity var(--transition-base) ease,
    transform 0.35s cubic-bezier(0.34, 1.56, 0.64, 1);
}

.libci-edge-leave-active {
  transition: opacity 0.18s ease;
}

.libci-edge-enter-from,
.libci-edge-leave-to {
  opacity: 0;
  transform: translateY(8px) scale(0.9);
}

.libci-trace-log-viewer__searchbar {
  display: flex;
  align-items: center;
  gap: var(--space-6);
  padding: var(--space-6) var(--space-10);
  border-bottom: 1px solid var(--libci-color-border);
  background: var(--libci-color-surface-bg);
  flex: none;
}

.libci-trace-log-viewer__search-input {
  width: 220px;
  flex: none;
}

.libci-trace-log-viewer__count {
  font-size: var(--text-sm);
  font-variant-numeric: tabular-nums;
  color: var(--libci-color-text-secondary);
  min-width: 3em;
  text-align: center;
  user-select: none;
}

.libci-trace-log-viewer__searchbtns {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  padding-left: var(--space-6);
  border-left: 1px solid var(--libci-color-border);
  margin-left: var(--space-2);
}

.libci-trace-log-viewer__search-close {
  margin-left: auto;
}

.libci-search-enter-active,
.libci-search-leave-active {
  transition:
    opacity 0.18s ease,
    transform 0.18s ease;
}

.libci-search-enter-from,
.libci-search-leave-to {
  opacity: 0;
  transform: translateY(-6px);
}
</style>

<!-- Time format / channel filter popover content is teleported to body, outside the scoped subtree:
     global (non-scoped) styles with the libci- prefix are required -->
<style>
.libci-trace-log-viewer__timeopts {
  padding: var(--space-xs) var(--space-2);
}

.libci-trace-log-viewer__timeopt-row {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
}

.libci-trace-log-viewer__timeopt-label {
  min-width: 32px;
  font-size: var(--text-sm);
  color: var(--libci-color-text-secondary);
}

.libci-trace-log-viewer__chanopts {
  min-width: 132px;
}

.libci-trace-log-viewer__textfilter {
  min-width: 220px;
  padding: var(--space-xs) var(--space-2);
}

/* Required: ANSI segments carry inline colors that nothing else can override. */
.libci-trace-log-viewer__hl {
  background-color: var(--libci-color-warning) !important;
  color: var(--libci-color-text-primary) !important;
  border-radius: var(--radius-xs);
}

.libci-trace-log-viewer__match--active .libci-trace-log-viewer__hl {
  background-color: var(--libci-color-warning-pressed) !important;
}
</style>
