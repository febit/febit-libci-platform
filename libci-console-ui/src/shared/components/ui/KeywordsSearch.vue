<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import i18n from "@/shared/i18n";

withDefaults(
  defineProps<{
    placeholder?: string;
    disabled?: boolean;
    clearable?: boolean;
    size?: "small" | "medium" | "large";
    width?: string;
    maxlength?: number;
  }>(),
  { clearable: true, width: "var(--control-lg)" },
);

const model = defineModel<string>("modelValue", { default: "" });

const { t } = i18n.global;
</script>

<template>
  <NInput
    v-model:value="model"
    :clearable="clearable"
    :disabled="disabled"
    :maxlength="maxlength"
    :placeholder="placeholder || t('cmp.keywordSearch.placeholder')"
    :size="size"
    :style="{ width }"
  >
    <template #prefix>
      <IconLucideSearch :size="size === 'small' ? 14 : 16" />
    </template>
  </NInput>
</template>
