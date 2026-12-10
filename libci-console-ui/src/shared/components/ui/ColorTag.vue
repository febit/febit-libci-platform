<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { NTag } from "naive-ui";
import { computed } from "vue";
import { useThemeMode } from "@/shared/composables/useThemeMode";
import { autoTagColor, tagColors } from "@/shared/utils/tagColors";

const props = withDefaults(
  defineProps<{
    label?: string;
    color?: string;
    size?: "tiny" | "small" | "medium" | "large";
    round?: boolean;
    bordered?: boolean;
    strong?: boolean;
  }>(),
  {
    size: "small",
    round: false,
    bordered: true,
    strong: false,
  },
);

const themeMode = useThemeMode();

const colorProps = computed(() => {
  const { bg, color, border } = props.color
    ? tagColors(props.color, themeMode.value)
    : autoTagColor(props.label ?? "", themeMode.value);
  return { color: { color: bg, textColor: color, borderColor: border } };
});
</script>

<template>
  <NTag :bordered="bordered" :round="round" :size="size" :strong="strong" v-bind="colorProps">
    <slot>{{ label }}</slot>
  </NTag>
</template>
