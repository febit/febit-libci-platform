<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { Component } from "vue";
import { usePreferencesStore } from "@/stores/preferences";

defineProps<{
  title: string;
  desc?: string;
  icon?: Component;
}>();

const preferences = usePreferencesStore();
</script>

<template>
  <header class="libci-page-head">
    <div class="libci-page-head__row">
      <div class="libci-page-head__leading">
        <h1 class="libci-page-title">
          <component :is="icon" v-if="icon" :size="22" class="libci-page-title__icon" />
          <span class="libci-page-title__text">{{ title }}</span>
        </h1>
        <div v-if="$slots.subtitle" class="libci-page-head__subtitle">
          <slot name="subtitle" />
        </div>
      </div>
      <div class="libci-page-head__extra">
        <slot name="extra" />
      </div>
    </div>
    <p v-if="desc && preferences.showPageHeaderDesc" class="libci-page-desc">
      {{ desc }}
    </p>
  </header>
</template>

<style scoped>
.libci-page-head {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  margin-bottom: 0;
}

.libci-page-desc {
  color: var(--libci-color-text-secondary);
  font-size: var(--text-base);
  line-height: 1.5;
  margin: 0;
}

.libci-page-head__row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-sm);
}

.libci-page-head__leading {
  display: flex;
  align-items: center;
  gap: var(--space-lg);
  min-width: 0;
}

.libci-page-title {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  min-width: 0;
  color: var(--libci-color-text-primary);
  font-size: var(--text-22);
  font-weight: 700;
  letter-spacing: -0.01em;
  margin: 0;
  padding-left: var(--space-md);
  position: relative;
  flex: 1 1 auto;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.libci-page-title::before {
  background: linear-gradient(180deg, var(--libci-color-primary), var(--libci-color-primary-hover));
  border-radius: var(--radius-xs);
  content: "";
  height: 24px;
  left: 0;
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  width: 3px;
}

.libci-page-head__subtitle {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  min-width: 0;
  padding-left: var(--space-lg);
  border-left: 1px solid var(--libci-color-border);
  color: var(--libci-color-text-secondary);
  font-size: var(--text-base);
  line-height: 1;
}

.libci-page-title__icon {
  flex-shrink: 0;
  color: var(--libci-color-primary);
}

.libci-page-title__text {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.libci-page-head__extra {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  flex-shrink: 0;
}
</style>
