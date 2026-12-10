<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { computed, inject } from "vue";
import { TABLE_TOOLBAR_KEY } from "@/shared/table/source";
import { logger } from "@/shared/utils/logger";

const props = withDefaults(
  defineProps<{
    name: string;
  }>(),
  {},
);

const ctx = inject(TABLE_TOOLBAR_KEY, null);
if (!ctx) {
  logger.warn(
    "table",
    `LcTableToolbarFilter name="${props.name}" is used outside <LcTableToolbar>; the active outline will not render.`,
  );
}

const active = computed(() => ctx?.filterActive(props.name) ?? false);
</script>

<template>
  <div :class="{ 'libci-filter-field--active': active, 'libci-input--changed': active }" class="libci-filter-field">
    <slot />
  </div>
</template>

<style scoped>
.libci-filter-field {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
}

.libci-filter-field--active :deep(.libci-segmented--filter) {
  box-shadow: 0 0 0 2px var(--libci-color-primary-soft);
}
</style>
