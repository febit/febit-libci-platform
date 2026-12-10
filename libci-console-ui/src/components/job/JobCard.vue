<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { JobVO } from "@/api/schema";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import { ENUMS, PIPELINE_STATUS_ICON } from "@/components/meta/enums";
import { isJobAttemptDurationLive, jobAttemptDurationText } from "@/domain/pipeline";
import { jobStatusAnimClass } from "@/components/meta/pipeline";
import { useDeadlineTick } from "@/shared/composables/useDeadlineTick";
import { durationNextChangeAt } from "@/shared/utils/time";

const props = defineProps<{ job: JobVO; active?: boolean }>();

const emit = defineEmits<{ select: [] }>();

const { t } = useI18n();

function onKeydown(event: KeyboardEvent): void {
  if (event.key === "Enter" || event.key === " ") {
    event.preventDefault();
    emit("select");
  }
}

const durationNow = useDeadlineTick({
  enabled: () => {
    const attempt = props.job.latestAttempt;
    return !!attempt?.status && !attempt.completedAt && isJobAttemptDurationLive(attempt.status);
  },
  nextAt: nowMs => durationNextChangeAt(props.job.latestAttempt?.startedAt, nowMs),
});

const status = computed(() => props.job.latestAttempt?.status ?? "created");
const statusIcon = computed(() => PIPELINE_STATUS_ICON[status.value] ?? undefined);
const statusAnimClass = computed(() => jobStatusAnimClass(status.value));

const durationText = computed(() => jobAttemptDurationText(props.job.latestAttempt, durationNow.value));
</script>

<template>
  <div
    :class="{ 'is-active': active }"
    :style="{
      '--rail': ENUMS.jobAttemptStatus[status]?.color ?? 'var(--libci-color-border)',
    }"
    class="libci-job-card"
    role="button"
    tabindex="0"
    @click="emit('select')"
    @keydown="onKeydown"
  >
    <span class="libci-job-card__rail" />

    <span class="libci-status-dot libci-job-card__dot">
      <component :is="statusIcon" v-if="statusIcon" :class="statusAnimClass" :size="12" />
      <span v-else class="libci-status-dot-empty" />
    </span>

    <div class="libci-job-card__body">
      <span class="libci-job-card__name libci-truncate">{{
        job.jobPlan?.name ?? t("feat.job.label.withId", { id: job.id })
      }}</span>
      <span class="libci-job-card__meta">
        <span class="libci-job-card__id">#{{ job.id }}</span>
        <span class="libci-job-card__stage">{{ job.jobPlan?.stage ?? "—" }}</span>
      </span>
    </div>

    <div class="libci-job-card__time">
      <span class="libci-job-card__duration">{{ durationText }}</span>
      <span class="libci-job-card__relative-time">
        <RelativeTime :value="job.latestAttempt?.startedAt ?? job.createdAt" live />
      </span>
    </div>
  </div>
</template>

<style scoped>
.libci-job-card {
  position: relative;
  display: flex;
  align-items: center;
  gap: 0;
  height: 52px;

  /* Reserves the out-of-flow rail's slot. */
  padding: 0 var(--space-sm) 0 3px;
  background: var(--libci-color-surface-bg);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-md);
  overflow: hidden;
  cursor: pointer;
  user-select: none;
  transition:
    background var(--transition-fast),
    border-color var(--transition-fast),
    box-shadow var(--transition-fast);
}

.libci-job-card:hover {
  background: var(--libci-color-bg-hover);
  border-color: var(--libci-color-border-hover);
  box-shadow: var(--libci-color-shadow-sm);
}

.libci-job-card.is-active {
  background: var(--libci-color-primary-alpha);
  border-color: var(--libci-color-primary-alpha-border);
  box-shadow: var(--libci-color-shadow-md);
}

.libci-job-card.is-active:hover {
  background: var(--libci-color-primary-soft);
  border-color: var(--libci-color-primary-alpha-border);
  box-shadow: var(--libci-color-shadow-lg);
}

.libci-job-card__rail {
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 3px;
  background: var(--rail);

  /* Only horizontal radii transition; the vertical radius stays at half height for the morph. */
  border-radius: 0 / 0 50% 50% 0;
  transition:
    width 0.18s var(--ease-standard),
    border-radius 0.18s var(--ease-standard);
}

.libci-job-card.is-active .libci-job-card__rail {
  width: 6px;
  border-radius: 0 6px 6px 0 / 0 50% 50% 0;
}

.libci-job-card__dot {
  background: var(--rail);
}

.libci-job-card__body {
  flex: 1 1 0%;
  min-width: 0;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: var(--space-2);
}

.libci-job-card__name {
  font-weight: 600;
  font-size: var(--text-base);
}

.libci-job-card__meta {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  font-size: var(--text-sm);
}

.libci-job-card__id {
  color: var(--libci-color-text-tertiary);
  font-variant-numeric: tabular-nums;
}

.libci-job-card__stage {
  color: var(--libci-color-text-secondary);
}

.libci-job-card__time {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: var(--space-2);
  padding-left: var(--space-sm);
  font-variant-numeric: tabular-nums;
}

.libci-job-card__duration {
  font-size: var(--text-sm);
  font-weight: 500;
  color: var(--libci-color-text-secondary);
}

.libci-job-card__relative-time {
  font-size: var(--text-xs);
  color: var(--libci-color-text-tertiary);
}
</style>
