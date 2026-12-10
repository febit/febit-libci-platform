<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script generic="T extends string" lang="ts" setup>
import type { EnumItem } from "@/domain/enums";
import { NRadioButton, NRadioGroup } from "naive-ui";
import { computed } from "vue";

const props = withDefaults(
  defineProps<{
    options: Record<string, EnumItem>;
    disabled?: boolean;
    name?: string;
    size?: "small" | "medium" | "large";
  }>(),
  { size: "medium" },
);

const model = defineModel<T | undefined>();

const selected = computed({
  get: () => model.value ?? null,
  set: value => {
    model.value = value == null ? undefined : (value as T);
  },
});

const items = computed(() => Object.entries(props.options).map(([value, def]) => ({ value, label: def.label() })));
</script>

<template>
  <NRadioGroup v-model:value="selected" :disabled="disabled" :name="name" :size="size">
    <NRadioButton v-for="opt in items" :key="opt.value" :label="opt.label" :value="opt.value" />
  </NRadioGroup>
</template>
