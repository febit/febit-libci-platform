<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import IconMdiPin from "~icons/mdi/pin";
import IconMdiPinOutline from "~icons/mdi/pin-outline";

const props = defineProps<{
  pinned: boolean;
  disabled?: boolean;
  title: string;
}>();

const emit = defineEmits<{
  (e: "toggle"): void;
}>();
</script>

<template>
  <NButton
    :aria-label="props.title"
    :aria-pressed="props.pinned"
    :class="{ 'is-active': props.pinned }"
    :disabled="props.disabled"
    :title="props.title"
    class="libci-pin-btn"
    quaternary
    @click.stop="emit('toggle')"
  >
    <IconMdiPin v-if="props.pinned" />
    <IconMdiPinOutline v-else />
  </NButton>
</template>

<!-- Not scoped: consumers such as the project switcher teleport to body, where scoped selectors cannot match -->
<style>
/* .n-button arm: Naive's button CSS is injected at runtime after this file, so equal specificity would lose */
.libci-pin-btn.n-button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 24px;
  height: 24px;
  padding: 0;
  border: none;
  background: transparent;
  border-radius: var(--radius-lg);
  cursor: pointer;
  color: var(--libci-color-text-tertiary);
  opacity: var(--libci-pin-reveal, 0);
  transition:
    opacity var(--ease-standard),
    color var(--ease-standard);
}

.libci-pin-btn.n-button:disabled {
  cursor: not-allowed;
  opacity: 0.4;
}

.libci-pin-btn.n-button:hover {
  background: var(--libci-color-bg-subtle);
  color: var(--libci-color-text-secondary);
}

.libci-pin-btn.n-button.is-active {
  opacity: 1;
  color: var(--libci-color-primary);
}

.libci-pin-btn:not(.is-active) svg {
  transform: rotate(30deg);
}

/* mdi icon forced to 16px: 1em inside a 24px button is only ~13px, which is too small */
.libci-pin-btn svg {
  width: 16px;
  height: 16px;
  transition: transform var(--ease-standard);
}
</style>
