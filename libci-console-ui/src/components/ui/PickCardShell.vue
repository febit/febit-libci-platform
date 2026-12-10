<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { Component } from "vue";

defineOptions({ name: "PickCardShell" });

defineProps<{
  title?: string;
  hint?: string;
  icon?: Component;
  iconColor?: string;
}>();

function onKeydown(event: KeyboardEvent): void {
  if (event.key === "Enter" || event.key === " ") {
    event.preventDefault();
    (event.currentTarget as HTMLElement).click();
  }
}
</script>

<template>
  <div class="libci-pick-card" role="button" tabindex="0" @keydown="onKeydown">
    <div :style="iconColor ? { color: iconColor } : undefined" class="libci-pick-card__icon">
      <component :is="icon" v-if="icon" :size="22" />
    </div>
    <div class="libci-pick-card__text">
      <p class="libci-pick-card__title libci-truncate">
        {{ title }}
      </p>
      <p class="libci-pick-card__hint">
        {{ hint }}
      </p>
    </div>
    <IconLucideChevronDown :size="18" class="libci-pick-card__arrow" />
  </div>
</template>

<style scoped>
.libci-pick-card {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  width: 100%;
  max-width: 400px;
  padding: var(--space-lg) var(--space-20);
  border: 2px dashed var(--libci-color-border);
  border-radius: var(--radius-lg);
  cursor: pointer;
  pointer-events: auto;
  transition:
    border-color var(--transition-base) ease,
    background var(--transition-base) ease;
}

.libci-pick-card:hover {
  border-color: var(--libci-color-border-hover);
  background: var(--libci-color-primary-soft);
}

.libci-pick-card__icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  flex-shrink: 0;
  border-radius: var(--radius-lg);
  background: var(--libci-color-primary-soft);
  color: var(--libci-color-primary);
}

.libci-pick-card__text {
  flex: 1;
  min-width: 0;
  text-align: left;
}

.libci-pick-card__title {
  margin: 0;
  font-size: var(--text-15);
  font-weight: 600;
  color: var(--libci-color-text-primary);
}

.libci-pick-card__hint {
  margin: var(--space-2) 0 0;
  font-size: var(--text-base);
  color: var(--libci-color-text-tertiary);
}

.libci-pick-card__arrow {
  flex-shrink: 0;
  color: var(--libci-color-text-tertiary);
}
</style>
