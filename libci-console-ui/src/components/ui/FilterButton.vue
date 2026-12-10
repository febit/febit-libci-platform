<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { Component } from "vue";

defineOptions({ name: "FilterButton" });

withDefaults(
  defineProps<{
    label?: string;
    icon?: Component;
    active?: boolean;
    maxWidth?: number;
  }>(),
  { label: undefined, icon: undefined, active: false, maxWidth: 120 },
);
</script>

<template>
  <NButton :class="{ 'is-filtering': active }" class="libci-filter-btn" quaternary>
    <component :is="icon" v-if="icon" :size="14" />
    <span :style="{ maxWidth: `${maxWidth}px` }" class="libci-filter-btn__label libci-truncate">{{ label }}</span>
    <IconLucideChevronDown :size="14" />
  </NButton>
</template>

<style scoped>
.libci-filter-btn {
  display: inline-flex;
  align-items: center;
  height: 28px;
  padding: 0 var(--space-sm);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-md);
  background: var(--libci-color-surface-bg);
  color: var(--libci-color-text-secondary);
  font-size: var(--text-sm);
  cursor: pointer;
  white-space: nowrap;
  transition:
    border-color var(--transition-fast),
    background var(--transition-fast),
    color var(--transition-fast);
}

/* NButton wraps default slot content in __content: spacing must target that wrapper, not the slot children */
.libci-filter-btn :deep(.n-button__content) {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
}

.libci-filter-btn:hover {
  border-color: var(--libci-color-border-hover);
  background: var(--libci-color-bg-hover);
}

.libci-filter-btn.is-filtering {
  border-color: var(--libci-color-primary-alpha-border);
  background: var(--libci-color-primary-alpha);
  color: var(--libci-color-primary);
}

.libci-filter-btn.is-filtering :deep(.n-button__content) {
  font-weight: 600;
}
</style>
