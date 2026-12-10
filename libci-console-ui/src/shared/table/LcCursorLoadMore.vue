<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script generic="N, Req" lang="ts" setup>
import type { Pager } from "./pager";
import { computed, onBeforeUnmount, onMounted, reactive, ref } from "vue";
import { useI18n } from "vue-i18n";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";

const props = defineProps<{ pager: Pager<N, Req> }>();
const { t } = useI18n();

// The pager updates must go through computed(); the status row follows an appended `source`.
const p = computed(() => reactive(props.pager));
const busy = computed(() => p.value.busy);
const hasMore = computed(() => p.value.hasNext);
const loadedCount = computed(() => p.value.loadedCount ?? 0);

const root = ref<HTMLElement | null>(null);
let scroller: HTMLElement | null = null;

function findScroller(): HTMLElement | null {
  const host = root.value?.closest(".libci-table-view");
  if (!host) {
    return null;
  }
  for (const sel of [
    ".n-data-table-base-table-body",
    ".n-data-table-base-table-body .n-scrollbar-container",
    ".n-data-table-base-table",
    ".n-data-table-base-table-container",
    ".n-data-table-wrapper",
    ".n-data-table",
  ]) {
    const candidate = host.querySelector<HTMLElement>(sel);
    if (candidate && candidate.scrollHeight > candidate.clientHeight) {
      return candidate;
    }
  }
  return (
    host.querySelector<HTMLElement>(".n-data-table-base-table-body")
    ?? host.querySelector<HTMLElement>(".n-data-table-base-table")
    ?? host.querySelector<HTMLElement>(".n-data-table-wrapper")
  );
}

function atBottom(el: HTMLElement): boolean {
  return el.scrollTop + el.clientHeight >= el.scrollHeight - 4;
}

function onScroll() {
  if (hasMore.value && !busy.value && scroller && atBottom(scroller)) {
    p.value.loadMore?.();
  }
}

onMounted(() => {
  scroller = findScroller();
  scroller?.addEventListener("scroll", onScroll, { passive: true });
});

onBeforeUnmount(() => {
  scroller?.removeEventListener("scroll", onScroll);
});
</script>

<template>
  <div
    v-show="loadedCount > 0 || hasMore"
    ref="root"
    :class="{ 'libci-table-view__pager--end': !hasMore }"
    class="libci-table-view__pager libci-table-view__pager--inline"
    role="status"
  >
    <LoadingDotsFade v-if="hasMore && busy" :size="14" />
    <span class="libci-table-view__pager-suffix">
      {{
        hasMore
          ? `${t("cmp.tableView.cursorLoaded", { total: loadedCount })}${busy ? ` · ${t("cmp.state.loading")}` : ""}`
          : t("cmp.tableView.cursorEnd", { total: loadedCount })
      }}
    </span>
  </div>
</template>
