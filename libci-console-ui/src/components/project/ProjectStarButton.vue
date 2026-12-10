<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import IconMdiStar from "~icons/mdi/star";
import IconMdiStarOutline from "~icons/mdi/star-outline";

const props = defineProps<{
  starred?: boolean;
  title: string;
}>();

const emit = defineEmits<{
  (e: "toggle"): void;
}>();
</script>

<template>
  <NButton
    :aria-label="props.title"
    :aria-pressed="props.starred"
    :class="{ 'is-active': props.starred }"
    :title="props.title"
    class="libci-star-btn"
    quaternary
    @click.stop="emit('toggle')"
  >
    <IconMdiStar v-if="props.starred" />
    <IconMdiStarOutline v-else />
  </NButton>
</template>

<!-- Not scoped: consumers such as the project switcher teleport to body, where scoped selectors cannot match -->
<style>
/* .n-button arm: Naive's button CSS is injected at runtime after this file, so equal specificity would lose */
.libci-star-btn.n-button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 20px;
  height: 20px;
  padding: 0;
  border: none;
  background: transparent;
  border-radius: var(--radius-lg);
  cursor: pointer;
  color: var(--libci-color-text-tertiary);
  transition: color var(--ease-standard);
}

.libci-star-btn.n-button:hover {
  background: var(--libci-color-bg-subtle);
  color: var(--libci-color-warning);
}

.libci-star-btn.n-button.is-active {
  color: var(--libci-color-warning);
}

/* mdi icon forced to 16px: 1em inside a 20px button is only ~13px, which is too small */
.libci-star-btn svg {
  width: 16px;
  height: 16px;
  transition: transform var(--ease-standard);
}
</style>
