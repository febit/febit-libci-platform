<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { JobAttemptStatus } from "@/api/schema";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideCalendarClock from "~icons/lucide/calendar-clock";
import IconLucideClock from "~icons/lucide/clock";
import IconLucideFileText from "~icons/lucide/file-text";
import { ENUMS, PIPELINE_STATUS_ICON } from "@/components/meta/enums";
import { jobAttemptDurationText } from "@/domain/pipeline";
import { jobStatusAnimClass } from "@/components/meta/pipeline";
import { STATUS_COLORS } from "@/shared/utils/statusColors";

const props = defineProps<{
  attempt: number;
  status: JobAttemptStatus;
  startedAt?: string | null;
  completedAt?: string | null;
  exitCode?: number | null;
}>();

defineEmits<{
  "switch-log": [attempt: number];
}>();

const { t } = useI18n();

const item = computed(() => ENUMS.jobAttemptStatus[props.status]);

const statusColor = computed(() => item.value?.color ?? STATUS_COLORS.neutral);
const statusLabel = computed(() => item.value?.label?.() ?? props.status);
const statusIcon = computed(() => PIPELINE_STATUS_ICON[props.status] ?? undefined);
const statusAnimClass = computed(() => jobStatusAnimClass(props.status));

const now = useNow({ scheduler: cb => useIntervalFn(cb, 1000) });
const durationText = computed(() =>
  jobAttemptDurationText(
    { status: props.status, startedAt: props.startedAt, completedAt: props.completedAt },
    now.value.getTime(),
  ),
);
</script>

<template>
  <div :class="`is-status-${status}`" class="libci-job-attempt-card">
    <Chip :color="statusColor" size="medium">
      <template #prefix>
        <component :is="statusIcon" v-if="statusIcon" :class="statusAnimClass" :size="14" />
      </template>
      {{ statusLabel }}
    </Chip>
    <span class="libci-job-attempt-card__idx">#{{ attempt }}</span>
    <span v-if="startedAt" class="libci-job-attempt-card__cell time-cell">
      <IconLucideCalendarClock :size="13" />
      <RelativeTime :value="startedAt" live />
    </span>

    <span class="libci-job-attempt-card__spacer" />

    <span v-if="exitCode != null" :class="{ 'is-danger': exitCode !== 0 }" class="libci-job-attempt-card__exit-code">
      exit {{ exitCode }}
    </span>
    <span v-if="startedAt != null || completedAt != null" class="libci-job-attempt-card__cell">
      <IconLucideClock :size="13" />
      {{ durationText }}
    </span>
    <NButton :icon="IconLucideFileText" quaternary size="small" @click="$emit('switch-log', attempt)">
      {{ t("feat.projectJobs.section.log.label") }}
    </NButton>
  </div>
</template>

<style scoped>
.libci-job-attempt-card {
  display: flex;
  align-items: center;
  gap: var(--space-md);
  padding: 0 var(--space-sm);
  height: var(--libci-bar-h);
  background: var(--libci-color-surface-bg);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-md);
  font-size: var(--text-sm);
  user-select: none;
}

.libci-job-attempt-card::before {
  content: "";
  width: 3px;
  align-self: stretch;
  margin: var(--space-6) 0;
  border-radius: var(--radius-xs);
  background: var(--libci-color-border);
  flex-shrink: 0;
}

.libci-job-attempt-card.is-status-success::before {
  background: var(--libci-color-success);
}

.libci-job-attempt-card.is-status-failed::before {
  background: var(--libci-color-danger);
}

.libci-job-attempt-card.is-status-running::before,
.libci-job-attempt-card.is-status-pending::before,
.libci-job-attempt-card.is-status-preparing::before,
.libci-job-attempt-card.is-status-scheduled::before,
.libci-job-attempt-card.is-status-manual::before {
  background: var(--libci-color-info);
}

.libci-job-attempt-card.is-status-canceling::before,
.libci-job-attempt-card.is-status-canceled::before {
  background: var(--libci-color-warning);
}

.libci-job-attempt-card__idx {
  font-variant-numeric: tabular-nums;
  font-weight: 600;
  font-size: var(--text-base);
  flex-shrink: 0;
  min-width: 32px;
}

.libci-job-attempt-card__cell {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
  color: var(--libci-color-text-secondary);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  flex-shrink: 0;
}

.libci-job-attempt-card__cell svg {
  color: var(--libci-color-text-tertiary);
  flex-shrink: 0;
}

.libci-job-attempt-card__cell.time-cell {
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  flex-shrink: 0;
}

.libci-job-attempt-card__spacer {
  flex: 1;
  min-width: 8px;
}

.libci-job-attempt-card__exit-code {
  font-variant-numeric: tabular-nums;
  font-family: monospace;
  font-size: var(--text-xs);
  color: var(--libci-color-text-tertiary);
  flex-shrink: 0;
}

.libci-job-attempt-card__exit-code.is-danger {
  color: var(--libci-color-danger);
}
</style>
