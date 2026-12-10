<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script generic="TRow, F" lang="ts" setup>
import type { TableSource } from "@/shared/table/source";
import { TABLE_TOOLBAR_KEY } from "@/shared/table/source";
import { NButton } from "naive-ui";
import { computed, provide, useSlots } from "vue";
import { useI18n } from "vue-i18n";

const props = withDefaults(
  defineProps<{
    source: TableSource<TRow, F>;
    clearable?: boolean;
  }>(),
  { clearable: true },
);

provide(TABLE_TOOLBAR_KEY, {
  // A getter, not a snapshot: the parent may replace the whole source (new filters / rowKey) and consumers must
  // observe the current one.
  get source() {
    return props.source as unknown as TableSource<unknown, Record<string, unknown>>;
  },
  filterActive: (name: string) => props.source.filterActive(name as keyof F),
});

const hasActiveFilter = computed(() => props.source.active.value);
const slots = useSlots();
const hasToolbar = computed(() =>
  Boolean(slots.default || slots.actions || (props.clearable && hasActiveFilter.value)),
);

const { t } = useI18n();
</script>

<template>
  <div v-if="hasToolbar" class="libci-toolbar">
    <div class="libci-filters">
      <slot />
      <NButton v-if="clearable && hasActiveFilter" size="tiny" text type="primary" @click="source.clearFilter()">
        {{ t("cmp.tableToolbar.action.clearFilters.label") }}
      </NButton>
    </div>
    <div class="libci-actions">
      <slot name="actions" />
    </div>
  </div>
</template>
