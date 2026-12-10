<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script generic="N, Req" lang="ts" setup>
import type { Pager } from "./pager";
import { NButton, NIcon } from "naive-ui";
import { computed, reactive } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideChevronLeft from "~icons/lucide/chevron-left";
import IconLucideChevronRight from "~icons/lucide/chevron-right";
import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";

const props = defineProps<{ pager: Pager<N, Req> }>();
const { t } = useI18n();

// The pager updates must go through computed(); the buttons must follow a replaced `source`.
const p = computed(() => reactive(props.pager));

const loadedCount = computed(() => p.value.loadedCount ?? 0);
const busy = computed(() => p.value.busy);
const hasPrev = computed(() => p.value.hasPrev);
const hasNext = computed(() => p.value.hasNext);
</script>

<template>
  <div class="libci-table-view__pager">
    <NButton
      :disabled="busy || !hasPrev"
      :title="t('cmp.tableView.action.prev.label')"
      size="small"
      tertiary
      type="primary"
      @click="p.prev()"
    >
      <template #icon>
        <NIcon :size="16">
          <IconLucideChevronLeft />
        </NIcon>
      </template>
    </NButton>

    <NButton
      :aria-busy="busy || undefined"
      :disabled="busy"
      :title="t('cmp.tableView.action.refresh.label')"
      size="small"
      tertiary
      type="primary"
      @click="p.refresh()"
    >
      <template #icon>
        <LoadingDotsFade v-if="busy" :size="16" />
        <NIcon v-else :size="16">
          <IconLucideRefreshCw />
        </NIcon>
      </template>
    </NButton>

    <NButton
      :disabled="busy || !hasNext"
      :title="t('cmp.tableView.action.next.label')"
      size="small"
      tertiary
      type="primary"
      @click="p.next()"
    >
      <template #icon>
        <NIcon :size="16">
          <IconLucideChevronRight />
        </NIcon>
      </template>
    </NButton>

    <span class="libci-table-view__pager-suffix">{{ t("cmp.tableView.cursorLoaded", { total: loadedCount }) }}</span>
  </div>
</template>
