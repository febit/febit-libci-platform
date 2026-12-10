<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { MenuOption } from "naive-ui";

import { useStorage } from "@vueuse/core";

withDefaults(
  defineProps<{
    title?: string;
    menuOptions: MenuOption[];
    activeKey?: string | number | null;
  }>(),
  { title: "", activeKey: undefined },
);

const emit = defineEmits<{ select: [key: string | number] }>();

const collapsed = useStorage<boolean>("libci.sider.collapsed", false);
</script>

<template>
  <NLayoutSider
    v-model:collapsed="collapsed"
    :class="{ 'libci-is-collapsed': collapsed }"
    :collapsed-width="64"
    :width="240"
    class="libci-sidebar"
    collapse-mode="width"
    show-trigger="bar"
  >
    <div v-if="title" class="libci-sidebar__title">
      {{ title }}
    </div>
    <NMenu
      :collapsed="collapsed"
      :collapsed-icon-size="22"
      :collapsed-width="64"
      :options="menuOptions"
      :value="activeKey"
      @update:value="emit('select', $event)"
    />
  </NLayoutSider>
</template>

<style scoped>
.libci-sidebar.n-layout-sider {
  animation: libci-enter-left 460ms var(--ease-standard) both;
  background: var(--libci-color-nav-bg-grad);
  box-shadow: var(--libci-color-chrome-shadow-r);
  padding: var(--space-sm) 0;
}

.libci-sidebar__title {
  color: var(--libci-color-nav-text-muted);
  font-size: var(--text-sm);
  font-weight: 600;
  letter-spacing: 0.06em;
  overflow: hidden;
  padding: var(--space-md) var(--space-20) var(--space-sm);
  text-overflow: ellipsis;
  user-select: none;
  white-space: nowrap;
}

.libci-sidebar.libci-is-collapsed .libci-sidebar__title,
.libci-sidebar.libci-is-collapsed :deep(.n-menu-item-group-title) {
  display: none;
}

.libci-sidebar :deep(.n-layout-toggle-bar) {
  right: -18px;
  width: 26px;

  --n-bezier: cubic-bezier(0.22, 1, 0.36, 1);
  --n-color: transparent;
  --n-text-color: var(--libci-color-nav-toggle-text);
  --n-border-color: transparent;
  --n-toggle-button-color: transparent;
  --n-toggle-button-border: 1px solid transparent;
  --n-toggle-button-icon-color: var(--libci-color-nav-toggle-text);
  --n-toggle-bar-color: var(--libci-color-nav-toggle-bar);
  --n-toggle-bar-color-hover: var(--libci-color-nav-toggle-text);
}
</style>

<style>
/* Non-scoped: [data-theme] sits on <html>, and a scoped `:global(...)` prefix silently drops the rest of its selector. */
[data-theme="dark"] .libci-sidebar__title {
  text-shadow: var(--libci-color-glow-nav);
}
</style>
