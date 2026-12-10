<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SystemInfoItemVO } from "@/api/schema";
import { NInput, NTag } from "naive-ui";
import { computed, ref } from "vue";
import IconLucideCopy from "~icons/lucide/copy";
import { useCopyClipboard } from "@/shared/composables/useCopyClipboard";
import { formatBytes } from "@/shared/utils/size";
import { formatDate, formatDuration, formatExactTime, formatRelativeHint } from "@/shared/utils/time";

const props = defineProps<{
  item: SystemInfoItemVO;
}>();

const { t } = useI18n();
const { copy } = useCopyClipboard();

const FILTER_MIN_ENTRIES = 8;

// `SECRET` must always be hidden, never left to the `sensitive` flag alone.
const hidden = computed(() => props.item.sensitive || props.item.valueType === "SECRET");
const raw = computed(() => props.item.value ?? "");
const entries = computed(() => raw.value.split("\n").filter(entry => entry !== ""));
// A value is absent when it was never collected, is explicitly null, or is an empty LIST.
const absent = computed(() => {
  if (!props.item.present) {
    return true;
  }
  if (props.item.value === null) {
    return true;
  }
  if (props.item.valueType === "LIST" && entries.value.length === 0) {
    return true;
  }
  return false;
});
const boolOn = computed(() => raw.value === "true");
const isWebLink = computed(() => props.item.valueType === "URL" && /^https?:\/\//.test(raw.value));

const filterable = computed(() => entries.value.length > FILTER_MIN_ENTRIES);
const keyword = ref("");
const matched = computed(() => {
  // Ignore a leftover keyword when the filter box is not rendered: an invisible filter must not hide entries.
  const q = filterable.value ? keyword.value.trim().toLowerCase() : "";
  return q ? entries.value.filter(entry => entry.toLowerCase().includes(q)) : entries.value;
});

function copyEntries() {
  return copy(raw.value);
}

const text = computed(() => scaledText(props.item) ?? raw.value);

// Shared formatters treat 0 as missing, but 0 here is a real measurement.
function scaledText(item: SystemInfoItemVO): string | null {
  const value = item.value ?? "";
  switch (item.valueType) {
    case "BYTES": {
      const n = Number(value);
      return !Number.isFinite(n) ? null : n === 0 ? "0 B" : formatBytes(n);
    }
    case "DURATION": {
      const n = Number(value);
      return !Number.isFinite(n) ? null : n === 0 ? "0ms" : formatDuration(n);
    }
    case "DATETIME":
      return formatDateTime(value);
    case "PERCENT":
      return `${value}%`;
    case "BOOLEAN":
      return boolOn.value ? t("base.props.yes") : t("base.props.no");
    case "STRING":
    case "NUMBER":
    case "URL":
    case "SECRET":
    case "MULTILINE":
    case "LIST":
      return null;
  }
}

const DATE_ONLY = /^\d{4}-\d{2}-\d{2}$/;
const TIME_ONLY = /^\d{2}:\d{2}(?::\d{2}(?:\.\d+)?)?$/;

// `LocalDate` / `LocalTime` carry no zone: never pad them into a full timestamp.
function dateTimeShape(value: string): "date" | "time" | "datetime" {
  if (DATE_ONLY.test(value)) {
    return "date";
  }
  return TIME_ONLY.test(value) ? "time" : "datetime";
}

function formatDateTime(value: string): string {
  switch (dateTimeShape(value)) {
    case "date":
      return formatDate(value);
    case "time":
      return value;
    case "datetime":
      return formatExactTime(value) || value;
  }
}

const relativeText = computed(() => (dateTimeShape(raw.value) === "datetime" ? formatRelativeHint(raw.value) : ""));
</script>

<template>
  <span v-if="hidden" class="libci-system-info-value__secret">
    {{ t("feat.systemInfo.hidden") }}
    <NTag :bordered="false" size="small" type="error">
      {{ t("feat.systemInfo.sensitive") }}
    </NTag>
  </span>

  <span v-else-if="absent" class="libci-system-info-value__absent">{{ t("feat.systemInfo.notPresent") }}</span>

  <div v-else-if="item.valueType === 'LIST'" class="libci-system-info-value__list">
    <div
      :class="{ 'libci-system-info-value__list-head--floating': !filterable }"
      class="libci-system-info-value__list-head"
    >
      <div v-if="filterable" class="libci-system-info-value__list-filter">
        <NInput
          v-model:value="keyword"
          :placeholder="t('feat.systemInfo.filters.entries.placeholder')"
          class="libci-system-info-value__filter"
          clearable
          size="small"
        />
        <span class="libci-system-info-value__list-count">{{ matched.length }} / {{ entries.length }}</span>
      </div>
      <ActionButton
        :icon="IconLucideCopy"
        :tooltip="t('base.action.copy.tooltip')"
        quaternary
        size="tiny"
        @click="copyEntries"
      />
    </div>
    <ul class="libci-system-info-value__list-body">
      <li v-for="entry in matched" :key="entry" class="libci-system-info-value__list-entry">
        {{ entry }}
      </li>
    </ul>
  </div>

  <span
    v-else-if="item.valueType === 'BOOLEAN'"
    :class="boolOn ? 'libci-bool-chip--on' : 'libci-bool-chip--off'"
    class="libci-bool-chip libci-system-info-value__bool"
    >{{ text }}</span
  >

  <span v-else-if="item.valueType === 'DATETIME'" class="libci-system-info-value__datetime">
    <CopyableText :data-type="item.valueType" :value="text" class="libci-system-info-value" wrap />
    <span v-if="relativeText" class="libci-system-info-value__relative"> · {{ relativeText }} </span>
  </span>

  <CopyableText
    v-else
    :data-type="item.valueType"
    :href="isWebLink ? raw : undefined"
    :value="text"
    class="libci-system-info-value"
    wrap
  />
</template>

<style scoped>
.libci-system-info-value {
  word-break: break-all;
}

/* Numeric types use mono + tabular figures; non-http URLs (e.g. jdbc) match. */
.libci-system-info-value[data-type="NUMBER"],
.libci-system-info-value[data-type="PERCENT"],
.libci-system-info-value[data-type="BYTES"],
.libci-system-info-value[data-type="DURATION"],
.libci-system-info-value[data-type="DATETIME"],
.libci-system-info-value[data-type="URL"] {
  font-family: var(--font-mono);
  font-variant-numeric: tabular-nums;
}

.libci-system-info-value__absent {
  color: var(--libci-color-text-tertiary);
}

.libci-system-info-value__secret {
  display: inline-flex;
  align-items: center;
  gap: var(--space-6);
  color: var(--libci-color-text-tertiary);
  font-family: var(--font-mono);
}

.libci-system-info-value__datetime {
  display: inline-flex;
  flex-wrap: wrap;
  gap: var(--space-sm);
  align-items: center;
}

.libci-system-info-value__relative {
  color: var(--libci-color-text-tertiary);
  white-space: nowrap;
}

.libci-system-info-value[data-type="MULTILINE"] :deep(.libci-copyable__text) {
  max-height: 320px;
  padding: var(--space-sm);
  overflow: auto;
  background: var(--libci-color-bg-subtle);
  border-radius: var(--radius-sm);
}

.libci-system-info-value__list {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
}

/* Only direct .libci-async-btn children may be dimmed: the error-state retry button must stay legible. */
.libci-system-info-value__list-head {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: var(--space-sm);
}

.libci-system-info-value__list :deep(.libci-async-btn > .n-button) {
  opacity: 0.55;
  transition: opacity var(--transition-base) var(--ease-standard);
}

.libci-system-info-value__list :deep(.libci-async-btn > .n-button:hover) {
  opacity: 1;
}

/* Floating is used only when it is the lone action; the body must reserve the same corner. */
.libci-system-info-value__list-head--floating {
  position: absolute;
  top: var(--space-2);
  right: var(--space-2);
  z-index: 1;
}

.libci-system-info-value__list-head--floating ~ .libci-system-info-value__list-body {
  padding-right: calc(var(--space-section) + var(--space-sm));
}

.libci-system-info-value__list-filter {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  margin-right: auto;
  min-width: 0;
}

.libci-system-info-value__filter {
  width: 240px;
  max-width: 100%;
}

/* The match count must never shrink or wrap. */
.libci-system-info-value__list-count {
  flex-shrink: 0;
  color: var(--libci-color-text-tertiary);
  font-family: var(--font-mono);
  font-size: var(--text-sm);
}

.libci-system-info-value__list-body {
  max-height: 320px;
  margin: 0;
  padding: var(--space-sm) var(--space-sm) var(--space-sm) var(--space-lg);
  overflow: auto;
  background: var(--libci-color-bg-subtle);
  border-radius: var(--radius-sm);
  font-family: var(--font-mono);
  font-size: var(--text-sm);
  line-height: 1.6;
}

/* Row hover must stay neutral: it must not imply clickability. */
.libci-system-info-value__list-entry {
  padding: var(--space-2) 0;
  border-radius: var(--radius-md);
  overflow-wrap: anywhere;
}

.libci-system-info-value__list-entry:hover {
  background: var(--libci-color-bg-hover);
}

.libci-system-info-value__list-entry::marker {
  color: var(--libci-color-text-tertiary);
}
</style>
