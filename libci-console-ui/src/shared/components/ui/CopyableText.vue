<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { NButton, NTooltip } from "naive-ui";
import { computed } from "vue";
import { useCopyClipboard } from "@/shared/composables/useCopyClipboard";
import i18n from "@/shared/i18n";

type CopyableTextTone = "default" | "danger";

const props = withDefaults(
  defineProps<{
    value?: string | null;
    placeholder?: string;
    copyable?: boolean;
    mono?: boolean;
    tooltip?: string;
    wrap?: boolean;
    href?: string;
    tone?: CopyableTextTone;
  }>(),
  {
    placeholder: "—",
    copyable: true,
    mono: false,
    wrap: false,
    tone: "default",
  },
);

// Resolved at render time, not at module evaluation: the default label must follow the current locale.
const tooltip = computed(() => {
  // Touch the locale so the computed re-evaluates on a language switch; test i18n mocks may omit it.
  void i18n.global.locale?.value;
  return props.tooltip ?? i18n.global.t("base.action.copy.tooltip");
});

const { copy } = useCopyClipboard();
const hasValue = computed(() => props.value != null && props.value !== "");
const textClass = computed(() => [
  "libci-copyable__text",
  {
    "libci-mono": props.mono,
    "libci-copyable__text--danger": props.tone === "danger",
    "libci-copyable__text--wrap": props.wrap,
  },
]);

function onCopy() {
  void copy(props.value ?? undefined);
}
</script>

<template>
  <div class="libci-copyable">
    <a v-if="href" :class="textClass" :href="href" :title="value ?? undefined" rel="noopener" target="_blank">{{
      value || placeholder
    }}</a>
    <span v-else :class="textClass" :title="value ?? undefined">{{ value || placeholder }}</span>
    <NTooltip v-if="copyable && hasValue" trigger="hover">
      <template #trigger>
        <NButton :title="tooltip" size="tiny" text @click="onCopy">
          <IconLucideCopy :size="14" />
        </NButton>
      </template>
      {{ tooltip }}
    </NTooltip>
  </div>
</template>
