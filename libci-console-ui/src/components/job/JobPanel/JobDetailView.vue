<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { JobVO } from "@/api/schema";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import { ENUMS, PIPELINE_STATUS_ICON } from "@/components/meta/enums";
import { jobAttemptDurationText } from "@/domain/pipeline";
import { jobStatusAnimClass } from "@/components/meta/pipeline";
import { STATUS_COLORS } from "@/shared/utils/statusColors";

defineOptions({ name: "JobDetailView" });

const props = defineProps<{
  job: JobVO;
}>();

const { t } = useI18n();

function text(value?: string | number | null): string {
  if (value === undefined || value === null || value === "") {
    return "—";
  }
  return String(value);
}

const attempt = computed(() => props.job.latestAttempt);

const statusItem = computed(() => (attempt.value?.status ? ENUMS.jobAttemptStatus[attempt.value.status] : undefined));
const statusColor = computed(() => statusItem.value?.color ?? STATUS_COLORS.neutral);
const statusLabel = computed(() => statusItem.value?.label?.() ?? attempt.value?.status ?? "—");
const statusIcon = computed(() => (attempt.value?.status ? PIPELINE_STATUS_ICON[attempt.value.status] : undefined));
const statusAnimClass = computed(() => (attempt.value?.status ? jobStatusAnimClass(attempt.value.status) : ""));

const now = useNow({ scheduler: cb => useIntervalFn(cb, 1000) });
const durationText = computed(() => jobAttemptDurationText(attempt.value, now.value.getTime()));
</script>

<template>
  <div class="libci-job-detail">
    <div class="libci-job-detail__body">
      <DescGroup :title="t('feat.projectJobs.section.overview.label')">
        <NDescriptionsItem :label="t('entity.job.props.name.label')">
          {{ text(job.jobPlan?.name) }}
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.jobAttempt.props.status.label')">
          <Chip v-if="statusItem" :color="statusColor" size="small">
            <template #prefix>
              <component :is="statusIcon" v-if="statusIcon" :class="statusAnimClass" :size="14" />
            </template>
            {{ statusLabel }}
          </Chip>
          <span v-else>{{ statusLabel }}</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.job.props.stage.label')">
          {{ text(job.jobPlan?.stage) }}
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.job.props.id.label')">
          <CopyableText :value="job.id != null ? String(job.id) : null" mono />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.job.props.iid.label')">
          <span class="mono">{{ text(job.iid) }}</span>
        </NDescriptionsItem>
      </DescGroup>

      <DescGroup :title="t('feat.projectJobs.section.context.label')">
        <NDescriptionsItem :label="t('entity.job.props.project.label')">
          {{ text(job.project?.name) }}
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.job.props.gitRepo.label')">
          {{ text(job.gitRepo?.name) }}
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.job.props.pipeline.label')">
          <CopyableText :value="job.pipeline ? `#${job.pipeline.iid ?? job.pipeline.id}` : null" mono />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.job.props.pipelinePlan.label')">
          {{ text(job.pipelinePlan?.name) }}
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.job.props.commit.label')">
          <CommitShaDisplay :sha="job.pipelinePlan?.commitSha ?? null" />
        </NDescriptionsItem>
      </DescGroup>

      <DescGroup :title="t('feat.projectJobs.section.execution.label')">
        <NDescriptionsItem :label="t('entity.jobAttempt.props.attempt.label')">
          <span class="mono">{{ text(attempt?.attempt) }}</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.jobAttempt.props.runner.label')">
          {{ text(attempt?.runner?.name) }}
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.jobAttempt.props.exitCode.label')">
          <span v-if="attempt?.exitCode != null" :class="{ 'is-danger': attempt.exitCode !== 0 }" class="mono">{{
            attempt.exitCode
          }}</span>
          <span v-else>—</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.jobAttempt.props.failureReason.label')">
          {{ text(attempt?.failureReason) }}
        </NDescriptionsItem>
      </DescGroup>

      <DescGroup :title="t('feat.projectJobs.section.timeline.label')">
        <NDescriptionsItem :label="t('entity.jobAttempt.props.scheduledAt.label')">
          <RelativeTime v-if="attempt?.scheduledAt" :value="attempt.scheduledAt" live />
          <span v-else>—</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.jobAttempt.props.startedAt.label')">
          <RelativeTime v-if="attempt?.startedAt" :value="attempt.startedAt" live />
          <span v-else>—</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.jobAttempt.props.completedAt.label')">
          <RelativeTime v-if="attempt?.completedAt" :value="attempt.completedAt" live />
          <span v-else>—</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.jobAttempt.props.duration.label')">
          <span class="mono">{{ durationText }}</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.jobAttempt.props.manualConfirmedAt.label')">
          <RelativeTime v-if="attempt?.manualConfirmedAt" :value="attempt.manualConfirmedAt" live />
          <span v-else>—</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.jobAttempt.props.manualConfirmedBy.label')">
          {{ text(attempt?.manualConfirmedBy) }}
        </NDescriptionsItem>
      </DescGroup>
    </div>
  </div>
</template>

<style scoped>
.libci-job-detail__body {
  padding: var(--space-md);
  display: flex;
  flex-direction: column;
}

.mono {
  font-variant-numeric: tabular-nums;
  font-family: ui-monospace, "JetBrains Mono", SFMono-Regular, Menlo, Consolas, monospace;
}

.is-danger {
  color: var(--libci-color-danger);
}
</style>
