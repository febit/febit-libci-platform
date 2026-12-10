<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { EnumItem, EnumValue } from "@/domain/enums";
import { enumKeyOf, TONE_COLORS } from "@/domain/enums";
import { NTag } from "naive-ui";
import { computed } from "vue";
import { useThemeMode } from "@/shared/composables/useThemeMode";
import { tagColors } from "@/shared/utils/tagColors";

const props = withDefaults(
  defineProps<{
    options: Record<string, EnumItem>;
    value?: EnumValue | null;
    size?: "small" | "medium" | "large" | "tiny";
    bordered?: boolean;
    round?: boolean;
    iconSize?: number;
    closable?: boolean;
  }>(),
  { size: "small", bordered: true, iconSize: 16, closable: false },
);

const emit = defineEmits<{ (e: "close"): void }>();

const key = computed(() => (props.value == null ? "" : String(props.value)));

const item = computed(() => {
  const resolved = enumKeyOf(props.options, props.value);
  return resolved == null ? undefined : props.options[resolved];
});
const label = computed(() => item.value?.label?.() ?? key.value);

const asTag = computed(() => {
  const it = item.value;
  if (!it) {
    return false;
  }
  if (it.asTag !== undefined) {
    return it.asTag;
  }
  return !it.icon;
});

const themeMode = useThemeMode();

const tagColorProps = computed(() => {
  const base = item.value?.color ?? (item.value?.theme ? TONE_COLORS[item.value.theme] : undefined);
  if (!base) {
    return { type: "default" as const };
  }
  const { bg, color: fg, border } = tagColors(base, themeMode.value);
  return { color: { color: bg, textColor: fg, borderColor: border } };
});
</script>

<template>
  <NTag
    v-if="asTag && item"
    :bordered="bordered"
    :closable="closable"
    :round="round"
    :size="size"
    v-bind="tagColorProps"
    @close="emit('close')"
  >
    <component
      :is="item.icon"
      v-if="item.icon"
      :color="item.iconColor"
      :height="iconSize"
      :width="iconSize"
      class="libci-enum-display__tag-icon"
    />
    {{ label }}
  </NTag>

  <span v-else-if="item?.icon" class="libci-enum-display libci-enum-display--icon">
    <component
      :is="item.icon"
      :color="item.iconColor"
      :height="iconSize"
      :width="iconSize"
      class="libci-enum-display__icon"
    />
    <span class="libci-enum-display__label">{{ label }}</span>
  </span>

  <span v-else class="libci-enum-display">{{ label }}</span>
</template>

<style scoped>
.libci-enum-display {
  display: inline-flex;
  align-items: center;
  font-size: var(--text-base);
  line-height: 1;
  white-space: nowrap;
}

.libci-enum-display--icon {
  gap: var(--space-6);
}

.libci-enum-display__icon {
  flex-shrink: 0;
}

.libci-enum-display__label {
  white-space: nowrap;
}

.libci-enum-display__tag-icon {
  flex-shrink: 0;
  margin-right: var(--space-xs);
}
</style>
