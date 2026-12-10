<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { NDatePicker } from "naive-ui";
import { computed } from "vue";
import i18n from "@/shared/i18n";

const props = withDefaults(
  defineProps<{
    placeholder?: string;
    clearable?: boolean;
    disabled?: boolean;
    size?: "small" | "medium" | "large";
  }>(),
  { clearable: true, size: "medium" },
);

/** Contract: the stored `to` is exclusive, so the displayed day falls back by one. */
function parseDateRangeValue(value: DateRangeValue): [number, number] | null {
  if (!value) {
    return null;
  }
  const from = value.from ? new Date(value.from).getTime() : Number.NaN;
  const to = value.to ? new Date(value.to) : null;
  if (Number.isNaN(from) || !to || Number.isNaN(to.getTime())) {
    return null;
  }
  to.setDate(to.getDate() - 1);
  return [from, to.getTime()];
}

const { t } = i18n.global;

const model = defineModel<DateRangeValue>({ required: true });

/** Writes through the setter: the model stays the {from, to} wire shape, never display timestamps. */
const display = computed<[number, number] | null>({
  get: () => parseDateRangeValue(model.value),
  set: v => {
    model.value = serializeDateRange(v);
  },
});

const resolvedPlaceholder = computed(() => props.placeholder ?? t("cmp.dateRangePicker.placeholder"));
</script>

<script lang="ts">
export type DateRangeValue = { from?: string; to?: string } | null;

/** Contract: `to` is exported as next-day 00:00 (end exclusive), second precision. */
export function serializeDateRange(range: [number, number] | null | undefined): DateRangeValue {
  if (!range) {
    return null;
  }
  const from = new Date(range[0]);
  const to = new Date(range[1]);
  to.setDate(to.getDate() + 1);
  const isoSecond = (d: Date) => `${d.toISOString().slice(0, 19)}Z`;
  return { from: isoSecond(from), to: isoSecond(to) };
}

/** Default filter window: 00:00 of the same day `months` months back → today 00:00 (`to` stays end-exclusive). */
export function recentMonthsRange(months: number): DateRangeValue {
  const now = new Date();
  const start = new Date(now.getFullYear(), now.getMonth() - months, 1);
  // Clamp the day so 3/31 minus a month lands on 2/28-29 instead of overflowing into March.
  start.setDate(Math.min(now.getDate(), new Date(start.getFullYear(), start.getMonth() + 1, 0).getDate()));
  const end = new Date(now.getFullYear(), now.getMonth(), now.getDate());
  return serializeDateRange([start.getTime(), end.getTime()]);
}
</script>

<template>
  <NDatePicker
    v-model:value="display"
    :clearable="clearable"
    :disabled="disabled"
    :placeholder="resolvedPlaceholder"
    :size="size"
    fast-month-select
    fast-year-select
    type="daterange"
  />
</template>
