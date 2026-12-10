<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script generic="K extends string" lang="ts" setup>
import type { SectionNavItem } from "@/shared/components/ui/sectionNav";

const props = withDefaults(
  defineProps<{
    items: SectionNavItem<K>[];
    active: K;
    navLabel: string;
    gap?: boolean;
    navTop?: string;
    tailMinHeight?: string;
    /** Must be a callback, not a Ref prop: the template unwraps refs, so a Ref cannot cross the boundary. */
    setContentEl?: (el: HTMLElement | null) => void;
  }>(),
  {
    gap: false,
    navTop: "0px",
    tailMinHeight: "30vh",
    setContentEl: undefined,
  },
);

const emit = defineEmits<{ (e: "select", key: K): void }>();
</script>

<template>
  <div
    :class="{ 'libci-section-layout--gap': props.gap }"
    :style="{ '--libci-section-nav-top': props.navTop, '--libci-section-tail': props.tailMinHeight }"
    class="libci-section-layout"
  >
    <nav :aria-label="props.navLabel" class="libci-section-layout__nav">
      <NButton
        v-for="s in props.items"
        :key="s.key"
        :aria-current="props.active === s.key ? 'true' : undefined"
        :class="{ 'is-active': props.active === s.key, 'is-danger': s.danger }"
        class="libci-section-nav__item libci-section-layout__item"
        quaternary
        @click="emit('select', s.key)"
      >
        <component :is="s.icon" :size="16" class="libci-section-layout__icon" />
        <span>{{ s.label }}</span>
      </NButton>
    </nav>

    <div :ref="el => props.setContentEl?.(el as HTMLElement | null)" class="libci-section-layout__content">
      <slot />
      <div aria-hidden="true" class="libci-section-layout__tail" />
    </div>
  </div>
</template>

<style scoped>
.libci-section-layout {
  display: grid;
  grid-template-columns: 220px minmax(0, 1fr);
  align-items: start;
}

.libci-section-layout--gap {
  gap: var(--space-section);
}

.libci-section-layout__nav {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  position: sticky;
  top: var(--libci-section-nav-top, 0);
  align-self: start;
  padding-right: var(--space-section);
}

.libci-section-layout__icon {
  flex-shrink: 0;
}

.libci-section-layout__content {
  justify-self: center;
  min-width: 0;
  max-width: 780px;
  width: 100%;
}

.libci-section-layout__tail {
  min-height: var(--libci-section-tail, 30vh);
}
</style>
