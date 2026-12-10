<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts"></script>

<script generic="TRow" lang="ts" setup>
import type { Ref } from "vue";
import { computed, nextTick, onBeforeUnmount, onMounted, ref, shallowRef, watch } from "vue";
import type { AppError } from "@/shared/contract";

import { normalizeError } from "@/shared/http/error";

import LoadingDots from "@/shared/components/ui/LoadingDots.vue";
import "@/styles/animations.css";

export interface PullToLoadExposed<TRow> {
  readonly rows: readonly TRow[];
  readonly loading: boolean;
  readonly error: AppError | null;
  refresh: () => Promise<void>;
  loadNewer: () => Promise<boolean>;
  loadOlder: () => Promise<boolean>;
}

interface Props {
  fetchInitial?: () => Promise<TRow[]>;
  fetchNewer: () => Promise<TRow[]>;
  fetchOlder?: () => Promise<TRow[]>;
  keyOf: (row: TRow) => string | number;
  immediate?: boolean;
  cardHeight?: number;
  /** px gap between cards; added to `cardHeight` to form the virtual list item pitch. */
  rowGap?: number;
  /** CSS padding for the scroll viewport, preserving the per-page card-container insets. */
  contentPadding?: string;
  /** Display rows. Defaults to the internally fetched `rows`; pass merged/snapshot rows from the parent. */
  items?: TRow[];
  hasMoreBy?: (rows: TRow[]) => boolean;
}

const props = withDefaults(defineProps<Props>(), {
  immediate: true,
  cardHeight: 52,
});

const cardHeight = props.cardHeight;
const itemSize = computed(() => cardHeight + (props.rowGap ?? 0));
const renderItems = computed<TRow[]>(() => props.items ?? rows.value);
// vueuc 的 VirtualList 要求 items 为 Record<string, any>[]；TRow 是无约束泛型，此处仅向下断言给虚拟列表，不改变对外契约
const virtualListItems = computed(() => renderItems.value as unknown as Record<string, unknown>[]);
const overscrollMax = Math.round(cardHeight * 1.2);
const lockedOffset = cardHeight;
const springBackMs = 260;

const rows = shallowRef<TRow[]>([]) as Ref<TRow[]>;
const loading = ref(false);
const loadingTop = ref(false);
const loadingMore = ref(false);
const hasMore = ref(true);
const error = ref<AppError | null>(null);

const scrollEl = ref<HTMLElement | null>(null);
const hasMoreBy = props.hasMoreBy ?? ((list: TRow[]) => list.length > 0);

/** Hard cap on retained rows. PullToLoad uses a virtual list, so this bounds buffered data rather than mounted DOM nodes.
 *  Oldest rows are dropped once the feed grows past this and can be re-pulled through the older-direction gesture. */
const MAX_RETAINED_ROWS = 300;

function retainMaxRows(): void {
  if (rows.value.length > MAX_RETAINED_ROWS) {
    rows.value = rows.value.slice(0, MAX_RETAINED_ROWS);
  }
}

/** A page fetch in flight across a refresh() belongs to the previous window: appending it would duplicate rows. */
let generation = 0;

let refreshQueued = false;

async function loadInitial() {
  if (loading.value) {
    // Callers refresh on tab / project switches: dropping the request would leave the old window under the new filter.
    refreshQueued = true;
    return;
  }
  generation += 1;
  loading.value = true;
  error.value = null;
  try {
    const list = await (props.fetchInitial ?? props.fetchNewer)();
    rows.value = list;
    hasMore.value = hasMoreBy(list);
  } catch (e) {
    error.value = normalizeError(e);
  } finally {
    loading.value = false;
    if (refreshQueued) {
      refreshQueued = false;
      void loadInitial();
    }
  }
}

function refresh() {
  return loadInitial();
}

async function loadNewer(): Promise<boolean> {
  if (loadingTop.value || !scrollEl.value) {
    return false;
  }
  const el = scrollEl.value;
  const prevScrollTop = el.scrollTop;
  const gen = generation;
  error.value = null;
  loadingTop.value = true;
  try {
    const list = await props.fetchNewer();
    if (gen !== generation) {
      return false;
    }
    if (list.length > 0) {
      const ids = new Set(rows.value.map(r => props.keyOf(r)));
      const added = list.filter(r => !ids.has(props.keyOf(r)));
      rows.value = [...added, ...rows.value];
      retainMaxRows();
      await nextTick();
      // Anchor the viewport on the previously-first row. Use prevScrollTop + added*itemSize rather than
      // (scrollHeight - prevScrollHeight): retainMaxRows may have trimmed the oldest rows while at the cap,
      // which would otherwise shift the anchor by the number of dropped rows and jump the view.
      el.scrollTop = prevScrollTop + added.length * itemSize.value;
    }
    return true;
  } catch (e) {
    if (gen === generation) {
      error.value = normalizeError(e);
    }
    return false;
  } finally {
    loadingTop.value = false;
  }
}

async function loadOlder(): Promise<boolean> {
  if (!props.fetchOlder || loadingMore.value) {
    return false;
  }
  const gen = generation;
  loadingMore.value = true;
  error.value = null;
  try {
    const list = await props.fetchOlder();
    if (gen !== generation) {
      return false;
    }
    const ids = new Set(rows.value.map(r => props.keyOf(r)));
    rows.value = [...rows.value, ...list.filter(r => !ids.has(props.keyOf(r)))];
    retainMaxRows();
    hasMore.value = hasMoreBy(list);
    return true;
  } catch (e) {
    if (gen === generation) {
      error.value = normalizeError(e);
    }
    return false;
  } finally {
    loadingMore.value = false;
  }
}

const pullDir = ref<"top" | "bottom" | null>(null);
const overscrollOffset = ref(0);
const overscrollActive = ref(false);
let suppressingPull = false;
let springTimer: ReturnType<typeof setTimeout> | null = null;
let disposed = false;

const overscrollTransform = computed(() => {
  const offset = overscrollOffset.value;
  if (offset <= 0) {
    return undefined;
  }
  const sign = pullDir.value === "bottom" ? -1 : 1;
  return `translateY(${sign * offset}px)`;
});

const topProgress = computed(() => (pullDir.value === "top" ? Math.min(overscrollOffset.value / lockedOffset, 1) : 0));
const bottomProgress = computed(() =>
  pullDir.value === "bottom" ? Math.min(overscrollOffset.value / lockedOffset, 1) : 0,
);

const scrollInnerTransition = computed(() => {
  if (overscrollActive.value) {
    return undefined;
  }
  return `transform ${springBackMs}ms cubic-bezier(.34,1.3,.64,1)`;
});

function onWheel(e: WheelEvent) {
  const el = scrollEl.value;
  if (!el) {
    return;
  }
  const atTop = el.scrollTop <= 0;
  const atBottom = el.scrollTop + el.clientHeight >= el.scrollHeight - 1;
  const up = e.deltaY < 0;
  const down = e.deltaY > 0;

  if (suppressingPull || loadingTop.value || loadingMore.value) {
    return;
  }

  if (!overscrollActive.value) {
    if (atTop && up) {
      e.preventDefault();
      pullDir.value = "top";
      overscrollActive.value = true;
      return;
    }
    if (atBottom && down && props.fetchOlder) {
      e.preventDefault();
      pullDir.value = "bottom";
      overscrollActive.value = true;
      return;
    }
    return;
  }

  e.preventDefault();
  const delta = Math.abs(e.deltaY);
  const pulling = pullDir.value === "top" ? up : down;
  if (pulling) {
    const stiffness = 1 + (overscrollOffset.value / overscrollMax) * 2;
    overscrollOffset.value = Math.min(overscrollOffset.value + (delta ** 0.8 * 1.8) / stiffness, overscrollMax);
    if (overscrollOffset.value >= overscrollMax) {
      lockAndLoad();
    }
  } else {
    overscrollOffset.value = Math.max(overscrollOffset.value - delta, 0);
    if (overscrollOffset.value <= 0.5) {
      release();
    }
  }
}

function lockAndLoad() {
  const dir = pullDir.value;
  overscrollActive.value = false;
  if (springTimer) {
    clearTimeout(springTimer);
  }
  suppressingPull = true;
  overscrollOffset.value = lockedOffset;

  if (dir === "top" && rows.value.length === 0) {
    suppressingPull = false;
    endRubber();
    return;
  }

  const task = dir === "top" ? loadNewer() : loadOlder();

  void task.then(() => {
    if (disposed) {
      return;
    }
    springTimer = setTimeout(() => {
      suppressingPull = false;
      overscrollOffset.value = 0;
      pullDir.value = null;
    }, 700);
  });
}

function endRubber() {
  overscrollActive.value = false;
  overscrollOffset.value = 0;
  pullDir.value = null;
}

function release() {
  endRubber();
}

const virtualListRef = ref<{ getScrollContainer?: () => HTMLElement | null | undefined } | null>(null);

/** The pull gesture must listen on NVirtualList's own scroll container, not the (now non-scrolling) root. */
function ensureWheelBinding(): void {
  if (scrollEl.value?.isConnected) {
    return;
  }
  const el = virtualListRef.value?.getScrollContainer?.() ?? null;
  if (!el) {
    return;
  }
  if (scrollEl.value) {
    scrollEl.value.removeEventListener("wheel", onWheel);
  }
  scrollEl.value = el;
  el.addEventListener("wheel", onWheel, { passive: false });
}

function onListScroll(): void {
  if (!scrollEl.value?.isConnected) {
    ensureWheelBinding();
  }
}

onBeforeUnmount(() => {
  disposed = true;
  if (springTimer) {
    clearTimeout(springTimer);
  }
  if (scrollEl.value) {
    scrollEl.value.removeEventListener("wheel", onWheel);
  }
});

if (props.immediate) {
  void loadInitial();
}

onMounted(() => {
  void nextTick(ensureWheelBinding);
});

watch(renderItems, () => ensureWheelBinding());

const { t } = useI18n();

interface SideState {
  dir: "top" | "bottom";
  pulling: boolean;
  loading: boolean;
  done: boolean;
  visible: boolean;
  progress: number;
  armed: boolean;
  arrowRotate: string;
  loadingText: string;
  doneText: string;
}

interface SideInput {
  dir: "top" | "bottom";
  loading: boolean;
  progress: number;
  visible: boolean;
  loadingText: string;
  doneText: string;
}

function arrowRotate(dir: "top" | "bottom", progress: number): string {
  const flipped = progress >= 1;
  const pointsUp = dir === "top" ? flipped : !flipped;
  return pointsUp ? "0deg" : "180deg";
}

function buildSide(input: SideInput): SideState {
  const current = pullDir.value === input.dir;
  return {
    dir: input.dir,
    pulling: current && overscrollActive.value,
    loading: input.loading,
    done: !overscrollActive.value && current && !input.loading,
    visible: input.visible,
    progress: input.progress,
    armed: current && overscrollActive.value && input.progress >= 1,
    arrowRotate: arrowRotate(input.dir, input.progress),
    loadingText: input.loadingText,
    doneText: input.doneText,
  };
}

const sides = computed<SideState[]>(() => [
  buildSide({
    dir: "top",
    loading: loadingTop.value,
    progress: topProgress.value,
    visible: pullDir.value === "top",
    loadingText: t("cmp.pullToLoad.loading"),
    doneText: t("cmp.pullToLoad.updated"),
  }),
  buildSide({
    dir: "bottom",
    loading: loadingMore.value,
    progress: bottomProgress.value,
    visible: !!props.fetchOlder && pullDir.value === "bottom",
    loadingText: t("cmp.pullToLoad.loadingMore"),
    doneText: hasMore.value ? t("cmp.pullToLoad.loadedMore") : t("cmp.pullToLoad.loadedAll"),
  }),
]);

defineExpose({
  rows,
  loading,
  error,
  refresh,
  loadNewer,
  loadOlder,
});
</script>

<template>
  <div :style="{ '--libci-pull-card': `${cardHeight}px` }" class="libci-pull-to-load">
    <div
      :style="{ transform: overscrollTransform, transition: scrollInnerTransition, padding: contentPadding }"
      class="libci-pull-to-load__inner"
    >
      <NVirtualList
        ref="virtualListRef"
        :item-size="itemSize"
        :items="virtualListItems"
        class="libci-pull-to-load__list"
        @scroll="onListScroll"
      >
        <template #default="{ item }">
          <slot :row="item" />
        </template>
      </NVirtualList>
    </div>

    <template v-for="side in sides" :key="side.dir">
      <div
        v-show="side.visible"
        :class="[
          `is-${side.dir}`,
          { 'is-pulling': side.pulling, 'is-loading': side.loading, 'is-done': side.done, 'is-armed': side.armed },
        ]"
        class="libci-pull-status"
      >
        <div class="libci-pull-status__content">
          <span :style="{ '--progress': side.progress }" class="libci-pull-status__icon">
            <LoadingDots v-if="side.loading" :size="22" />

            <svg v-else-if="side.done" class="libci-pull-status__check" height="20" viewBox="0 0 24 24" width="20">
              <path
                class="libci-pull-status__check-path"
                d="M5 12.5l4.5 4.5L19 7.5"
                fill="none"
                pathLength="100"
                stroke-linecap="round"
                stroke-linejoin="round"
                stroke-width="2.6"
              />
            </svg>

            <template v-else-if="side.pulling">
              <svg class="libci-pull-status__ring" height="26" viewBox="0 0 24 24" width="26">
                <circle class="libci-pull-status__ring-track" cx="12" cy="12" fill="none" r="10" stroke-width="2" />
                <circle
                  :stroke-dasharray="100"
                  :stroke-dashoffset="100 - side.progress * 100"
                  class="libci-pull-status__ring-arc"
                  cx="12"
                  cy="12"
                  fill="none"
                  pathLength="100"
                  r="10"
                  stroke-width="2"
                />
              </svg>
              <svg
                :style="{ transform: `rotate(${side.arrowRotate})` }"
                class="libci-pull-status__arrow"
                height="26"
                viewBox="0 0 24 24"
                width="26"
              >
                <g class="libci-pull-status__arrow-bob">
                  <path
                    d="M12 19V5m0 0L7 10m5-5l5 5"
                    fill="none"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    stroke-width="2.6"
                    transform="translate(12 12) scale(0.5) translate(-12 -12)"
                  />
                </g>
              </svg>
            </template>
          </span>

          <span v-if="side.loading || side.done" class="libci-pull-status__text">
            <template v-if="side.loading">{{ side.loadingText }}</template>
            <template v-else>{{ side.doneText }}</template>
          </span>
        </div>
      </div>
    </template>
  </div>
</template>

<style scoped>
.libci-pull-to-load {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  position: relative;
}

.libci-pull-to-load__inner {
  order: 1;
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  will-change: transform;
}

.libci-pull-to-load__list {
  flex: 1;
  min-height: 0;
}

.libci-pull-status {
  order: 0;
  position: sticky;
  z-index: 2;
  height: 0;
  pointer-events: none;
}

.libci-pull-status.is-top {
  top: 0;
  order: 0;
}

.libci-pull-status.is-bottom {
  bottom: 0;
  order: 2;
}

.libci-pull-status__content {
  position: absolute;
  left: 0;
  right: 0;
  height: var(--libci-pull-card, 52px);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--space-sm);
  color: var(--libci-color-text-secondary);
  font-size: var(--text-sm);
  animation: libci-status-fade-in var(--transition-fast) ease-out;
}

.libci-pull-status.is-top .libci-pull-status__content {
  top: 0;
}

.libci-pull-status.is-bottom .libci-pull-status__content {
  bottom: 0;
}

.libci-pull-status__icon {
  position: relative;
  width: 28px;
  height: 28px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: var(--libci-color-bg-elevated);
  border: 1px solid var(--libci-color-border);
  box-shadow: var(--libci-color-shadow-sm);
  transform: scale(calc(0.85 + var(--progress, 0) * 0.2));
  transition: transform var(--transition-fast) ease-out;
}

.libci-pull-status__icon > * {
  grid-area: 1 / 1;
}

.libci-pull-status__ring {
  transform: rotate(-90deg);
}

.libci-pull-status__ring-track {
  stroke: var(--libci-color-border);
  opacity: 0.7;
}

.libci-pull-status__ring-arc {
  stroke: var(--libci-color-primary);
  stroke-linecap: round;
  transition: stroke-dashoffset 0.12s linear;
}

.libci-pull-status__arrow {
  color: var(--libci-color-text-secondary);
  transition: color var(--transition-base);
}

.libci-pull-status__arrow path {
  stroke: currentcolor;
}

.libci-pull-status.is-pulling .libci-pull-status__arrow-bob {
  animation: libci-status-arrow-bob 1.1s ease-in-out infinite;
}

.libci-pull-status.is-armed .libci-pull-status__arrow {
  color: var(--libci-color-primary);
}

.libci-pull-status.is-armed .libci-pull-status__icon {
  animation: libci-status-armed-pulse 0.9s ease-in-out infinite;
}

.libci-pull-status.is-loading .libci-loading-dots {
  color: var(--libci-color-primary);
}

.libci-pull-status__check path {
  stroke: var(--libci-color-success);
  stroke-dasharray: 100;
  stroke-dashoffset: 100;
}

.libci-pull-status.is-done .libci-pull-status__icon {
  animation: libci-status-pop 0.35s cubic-bezier(0.34, 1.56, 0.64, 1);
}

.libci-pull-status.is-done .libci-pull-status__check path {
  animation: libci-status-check 0.3s ease-out 0.08s forwards;
}

.libci-pull-status__text {
  animation: libci-status-fade-in var(--transition-base) ease-out;
}

.libci-pull-status.is-top .libci-pull-status__text {
  animation-name: libci-status-in-top;
}

.libci-pull-status.is-bottom .libci-pull-status__text {
  animation-name: libci-status-in-bottom;
}

@keyframes libci-status-check {
  to {
    stroke-dashoffset: 0;
  }
}

@keyframes libci-status-in-top {
  from {
    opacity: 0;
    transform: translateY(-4px);
  }

  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@keyframes libci-status-in-bottom {
  from {
    opacity: 0;
    transform: translateY(4px);
  }

  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@keyframes libci-status-arrow-bob {
  0%,
  100% {
    transform: translateY(-1.5px);
  }

  50% {
    transform: translateY(1.5px);
  }
}

@keyframes libci-status-armed-pulse {
  0%,
  100% {
    transform: scale(1.05);
  }

  50% {
    transform: scale(1.14);
  }
}
</style>
