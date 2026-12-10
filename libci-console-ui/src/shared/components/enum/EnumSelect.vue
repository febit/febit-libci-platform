<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SelectRenderLabel, SelectRenderTag } from "naive-ui";
import { NSelect } from "naive-ui";
import type { EnumItem, EnumValue } from "@/domain/enums";
import { enumKeyOf } from "@/domain/enums";
import { computed } from "vue";
import i18n from "@/shared/i18n";
import { renderEnumDisplay } from "./renderEnumDisplay";

const props = withDefaults(
  defineProps<{
    options: Record<string, EnumItem>;
    placeholder?: string;
    clearable?: boolean;
    filterable?: boolean;
    size?: "small" | "medium" | "large";
    multiple?: boolean;
    disabled?: boolean;
    renderLabel?: SelectRenderLabel;
    renderTag?: SelectRenderTag;
  }>(),
  { clearable: true, filterable: true },
);

const { t } = i18n.global;

type RealValue = EnumValue;

const model = defineModel<RealValue | RealValue[] | null | undefined>({ required: true });

const indexed = computed(() => ({
  items: Object.entries(props.options).map(([key, def]) => ({ label: def.label(), value: key })),
}));

function toKey(real: unknown): unknown {
  if (real == null) {
    return real;
  }
  return enumKeyOf(props.options, real) ?? real;
}

function toReal(key: unknown): RealValue | null {
  if (key == null) {
    return null;
  }
  const def = props.options[String(key)];
  return def?.value !== undefined ? def.value : String(key);
}

type ValueAtom = string | number;

function toKeys(value: RealValue | RealValue[] | null | undefined): ValueAtom | ValueAtom[] | null {
  if (props.multiple) {
    return Array.isArray(value) ? value.map(real => toKey(real) as ValueAtom) : [];
  }
  return toKey(value) as ValueAtom | null;
}

function toReals(value: ValueAtom | ValueAtom[] | null): RealValue | RealValue[] | null {
  if (props.multiple) {
    return Array.isArray(value) ? value.map(key => toReal(key) as RealValue) : [];
  }
  return toReal(value);
}

const keyModel = computed<ValueAtom | null | ValueAtom[]>({
  get: () => toKeys(model.value),
  set: value => {
    model.value = toReals(value);
  },
});

const defaultRenderLabel: SelectRenderLabel = option =>
  renderEnumDisplay(props.options, option.value as string, { size: props.size });

const defaultRenderTag: SelectRenderTag = ({ option }) =>
  renderEnumDisplay(props.options, option.value as string, {
    size: props.size,
  });
</script>

<template>
  <NSelect
    v-model:value="keyModel"
    :clearable="clearable"
    :disabled="disabled"
    :filterable="filterable"
    :multiple="multiple"
    :options="indexed.items"
    :placeholder="placeholder || t('cmp.enumSelect.placeholder')"
    :render-label="renderLabel ?? defaultRenderLabel"
    :render-tag="renderTag ?? defaultRenderTag"
    :size="size"
  />
</template>
