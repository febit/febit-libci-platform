<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { EnumItem, EnumValue } from "@/domain/enums";
import { enumKeyOf } from "@/domain/enums";
import { NTooltip } from "naive-ui";
import { computed } from "vue";
import { useThemeMode } from "@/shared/composables/useThemeMode";
import { NEUTRAL, tagColors } from "@/shared/utils/tagColors";

const props = withDefaults(
  defineProps<{
    options: Record<string, EnumItem>;
    value?: EnumValue | null;
    label?: boolean;
    size?: number;
    solid?: boolean;
  }>(),
  { value: "", label: false, size: 8, solid: false },
);

const themeMode = useThemeMode();

const displayKey = computed(
  () => enumKeyOf(props.options, props.value) ?? (props.value == null ? "" : String(props.value)),
);
const item = computed(() => props.options[displayKey.value]);
const labelText = computed(() => item.value?.label?.() ?? displayKey.value);

const dotStyle = computed(() => {
  const base = item.value?.color;
  if (!base) {
    const neutral = NEUTRAL[themeMode.value].color;
    return {
      "--libci-enum-dot-color": neutral,
      "--libci-enum-dot-size": `${props.size}px`,
    };
  }
  if (props.solid) {
    return {
      "--libci-enum-dot-color": base,
      "--libci-enum-dot-size": `${props.size}px`,
    };
  }
  // Take tagColors' fg (contrast), not bg.
  const { color: fg } = tagColors(base, themeMode.value);
  return {
    "--libci-enum-dot-color": fg,
    "--libci-enum-dot-size": `${props.size}px`,
  };
});
</script>

<template>
  <NTooltip :disabled="label" placement="top">
    <template #trigger>
      <span :aria-label="labelText" :class="`libci-enum-dot--${displayKey}`" :style="dotStyle" class="libci-enum-dot">
        <span class="libci-enum-dot__dot" />
        <span v-if="label" class="libci-enum-dot__label">{{ labelText }}</span>
      </span>
    </template>
    {{ labelText }}
  </NTooltip>
</template>

<style scoped>
.libci-enum-dot {
  display: inline-flex;
  align-items: center;
  gap: var(--space-6);
  font-size: var(--text-base);
  line-height: 1;
}

.libci-enum-dot__dot {
  width: var(--libci-enum-dot-size, 8px);
  height: var(--libci-enum-dot-size, 8px);
  border-radius: 50%;
  flex-shrink: 0;
  background: var(--libci-enum-dot-color, var(--libci-color-text-disabled));
  transition: background 0.3s ease;
}

.libci-enum-dot__label {
  color: var(--libci-color-text-primary);
  white-space: nowrap;
}

.libci-enum-dot--running .libci-enum-dot__dot {
  animation: libci-status-breathe 1.4s ease-in-out infinite;
}

.libci-enum-dot--waiting .libci-enum-dot__dot {
  animation: libci-status-spin 2s linear infinite;
  border-radius: 50%;
  background: transparent;
  border: 2px solid var(--libci-enum-dot-color, var(--libci-color-text-disabled));
  border-top-color: transparent;
}

.libci-enum-dot--manual .libci-enum-dot__dot,
.libci-enum-dot--blocked .libci-enum-dot__dot,
.libci-enum-dot--retry_resetting .libci-enum-dot__dot {
  animation: libci-status-pulse 2s ease-in-out infinite;
}

.libci-enum-dot--canceling .libci-enum-dot__dot {
  animation: libci-status-spin 1s linear infinite;
}

/* Only the static border is restored: animations are disabled elsewhere. */
@media (prefers-reduced-motion: reduce) {
  .libci-enum-dot--waiting .libci-enum-dot__dot {
    border: 2px solid var(--libci-enum-dot-color, var(--libci-color-text-disabled));
  }
}
</style>
