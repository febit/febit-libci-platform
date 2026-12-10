<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { TimeInput } from "@/shared/utils/time";
import { formatExactTime, formatRelativeTime, relativeNextChangeAt, toMillis } from "@/shared/utils/time";
import { NText, NTooltip } from "naive-ui";
import { computed, useAttrs } from "vue";

import { useDeadlineTick } from "@/shared/composables/useDeadlineTick";

defineOptions({ inheritAttrs: false });
const props = withDefaults(
  defineProps<{
    value?: TimeInput;
    live?: boolean;
  }>(),
  { value: undefined, live: true },
);

const attrs = useAttrs();

// Ticks at the exact boundary the label flips ("3 minutes ago" → "4 minutes ago"), never on a fixed cadence.
const now = useDeadlineTick({
  enabled: () => props.live && toMillis(props.value) > 0,
  nextAt: nowMs => relativeNextChangeAt(props.value, nowMs),
});

const exact = computed(() => formatExactTime(props.value));
const relative = computed(() => formatRelativeTime(props.value, now.value));
const hasValue = computed(() => exact.value !== "");
</script>

<template>
  <span v-if="!hasValue" class="libci-relative-time libci-relative-time--empty" v-bind="attrs">—</span>
  <NTooltip v-else trigger="hover">
    <template #trigger>
      <NText class="libci-relative-time" v-bind="attrs">
        {{ relative }}
      </NText>
    </template>
    {{ exact }}
  </NTooltip>
</template>

<style scoped>
.libci-relative-time--empty {
  color: var(--libci-color-text-tertiary);
}
</style>
