<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { Component } from "vue";
import { computed } from "vue";
import { useThemeMode } from "@/shared/composables/useThemeMode";
import { tagColors } from "@/shared/utils/tagColors";

type ChipSize = "tiny" | "small" | "medium" | "large";
type ChipTone =
  | "default"
  | "primary"
  | "success"
  | "warning"
  | "danger"
  | "info"
  | "queued"
  | "manual"
  | "canceling"
  | "canceled";

const props = withDefaults(
  defineProps<{
    size?: ChipSize;
    round?: boolean;
    bordered?: boolean;
    mono?: boolean;
    icon?: Component | null;
    tone?: ChipTone;
    color?: string | null;
  }>(),
  {
    size: "small",
    round: true,
    bordered: false,
    mono: false,
    icon: null,
    tone: "default",
    color: null,
  },
);

const rootClass = computed(() => [
  "libci-chip",
  `libci-chip--${props.size}`,
  props.round ? "libci-chip--round" : "libci-chip--square",
  props.bordered ? "libci-chip--bordered" : "libci-chip--plain",
  props.mono && "libci-chip--mono",
  `libci-chip--${props.tone}`,
]);

const themeMode = useThemeMode();

const colorStyle = computed(() => {
  if (!props.color) {
    return undefined;
  }
  const { bg, color, border } = tagColors(props.color, themeMode.value);
  return { "--chip-fg": color, "--chip-bg": bg, "--chip-border": border };
});
</script>

<template>
  <span :class="rootClass" :style="colorStyle">
    <component :is="icon" v-if="icon" class="libci-chip__icon" />
    <span v-if="$slots.prefix" class="libci-chip__prefix"><slot name="prefix" /></span>
    <span v-if="$slots.default" class="libci-chip__text libci-truncate"><slot /></span>
  </span>
</template>

<style scoped>
.libci-chip {
  --chip-bg: var(--libci-color-bg-hover);
  --chip-fg: var(--libci-color-text-secondary);
  --chip-border: var(--libci-color-border);

  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
  line-height: 1;
  font-weight: 500;
  color: var(--chip-fg);
  background: var(--chip-bg);
  border: 1px solid transparent;
  white-space: nowrap;
  user-select: none;
}

.libci-chip--bordered {
  border-color: var(--chip-border);
}

.libci-chip--round {
  border-radius: var(--radius-pill);
}

.libci-chip--square {
  border-radius: var(--radius-md);
}

.libci-chip--tiny {
  font-size: var(--text-xs);
  padding: var(--space-2) var(--space-6);
}

.libci-chip--small {
  font-size: var(--text-base);
  padding: var(--space-2) 7px;
}

.libci-chip--medium {
  font-size: var(--text-md);
  padding: 3px var(--space-10);
}

.libci-chip--large {
  font-size: var(--text-lg);
  padding: var(--space-xs) var(--space-md);
}

.libci-chip--mono {
  font-family: var(--font-mono);
  font-variant-numeric: tabular-nums;
}

.libci-chip__icon {
  width: 1em;
  height: 1em;
  flex: none;
  color: inherit;
}

.libci-chip__prefix {
  display: inline-flex;
  align-items: center;
  flex: none;
  color: inherit;
}

.libci-chip__text {
  min-width: 0;
}

.libci-chip--primary {
  --chip-bg: var(--libci-color-primary-alpha);
  --chip-fg: var(--libci-color-primary-text);
  --chip-border: var(--libci-color-primary-alpha-border);
}

.libci-chip--success {
  --chip-bg: var(--libci-color-success-bg);
  --chip-fg: var(--libci-color-success);
  --chip-border: color-mix(in srgb, var(--libci-color-success) 25%, transparent);
}

.libci-chip--warning {
  --chip-bg: var(--libci-color-warning-bg);
  --chip-fg: var(--libci-color-warning);
  --chip-border: color-mix(in srgb, var(--libci-color-warning) 25%, transparent);
}

.libci-chip--danger {
  --chip-bg: var(--libci-color-danger-bg);
  --chip-fg: var(--libci-color-danger);
  --chip-border: color-mix(in srgb, var(--libci-color-danger) 25%, transparent);
}

.libci-chip--info {
  --chip-bg: var(--libci-color-info-bg);
  --chip-fg: var(--libci-color-info);
  --chip-border: color-mix(in srgb, var(--libci-color-info) 25%, transparent);
}

.libci-chip--queued {
  --chip-bg: var(--libci-color-queued-bg);
  --chip-fg: var(--libci-color-queued);
  --chip-border: color-mix(in srgb, var(--libci-color-queued) 25%, transparent);
}

.libci-chip--manual {
  --chip-bg: var(--libci-color-manual-bg);
  --chip-fg: var(--libci-color-manual);
  --chip-border: color-mix(in srgb, var(--libci-color-manual) 25%, transparent);
}

.libci-chip--canceling {
  --chip-bg: var(--libci-color-canceling-bg);
  --chip-fg: var(--libci-color-canceling);
  --chip-border: color-mix(in srgb, var(--libci-color-canceling) 25%, transparent);
}

.libci-chip--canceled {
  --chip-bg: var(--libci-color-canceled-bg);
  --chip-fg: var(--libci-color-canceled);
  --chip-border: color-mix(in srgb, var(--libci-color-canceled) 25%, transparent);
}
</style>
