<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { PipelineLiteVO, StagePlanVO } from "@/api/schema";
import { NDescriptionsItem, NPopover } from "naive-ui";
import { computed } from "vue";
import { ENUMS } from "@/components/meta/enums";
import { isPipelineActive, pipelineDurationText } from "@/domain/pipeline";

const props = withDefaults(
  defineProps<{
    pipeline: PipelineLiteVO | null | undefined;
    showRef?: boolean;
    showStatusDot?: boolean;
  }>(),
  { showRef: false, showStatusDot: true },
);

const { t } = useI18n();

const stages = computed<StagePlanVO[]>(() => props.pipeline?.plan?.stages ?? []);

const now = useNow({ scheduler: cb => useIntervalFn(cb, 1000) });
const durationText = computed(() => {
  const p = props.pipeline;
  if (!p) {
    return "";
  }
  return isPipelineActive(p.status) ? pipelineDurationText(p, now.value.getTime()) : pipelineDurationText(p);
});

const hasExtra = computed(() => {
  const p = props.pipeline;
  if (!p) {
    return false;
  }
  const hasPlanOrRepo = !!p.plan || !!p.gitRepo;
  const hasStages = stages.value.length > 0;
  const hasTiming = !!p.startedAt || !!p.completedAt;
  const hasFailure = !!p.failureReason;
  return hasPlanOrRepo || hasStages || hasTiming || hasFailure;
});

const summary = computed(() => {
  const p = props.pipeline;
  if (!p) {
    return "";
  }
  const parts = [`#${p.iid}`];
  if (p.plan?.name) {
    parts.push(p.plan.name);
  }
  return parts.join(" · ");
});
</script>

<template>
  <span v-if="pipeline" class="libci-pipeline-display">
    <NPopover
      :delay="300"
      :disabled="!hasExtra"
      :duration="200"
      placement="right"
      style="max-width: var(--popover-max-width)"
      trigger="hover"
    >
      <template #trigger>
        <slot name="trigger">
          <span class="libci-pipeline-display__trigger">
            <EnumDot v-if="showStatusDot" :options="ENUMS.pipelineStatus" :value="pipeline.status" />
            <span class="libci-pipeline-display__summary libci-truncate">{{ summary }}</span>
            <span v-if="showRef && pipeline.plan?.ref" class="libci-pipeline-display__ref libci-mono">{{
              pipeline.plan.ref
            }}</span>
          </span>
        </slot>
      </template>

      <div class="libci-pipeline-pop">
        <div class="libci-pop-header">
          <EnumDot :options="ENUMS.pipelineStatus" :value="pipeline.status" />
          <span class="libci-pipeline-pop__title libci-truncate"
            >{{ t("entity.pipeline.props.summaryPrefix.label") }}{{ summary }}</span
          >
        </div>
        <DescGroup :columns="1">
          <NDescriptionsItem :label="t('base.props.status')">
            <EnumDot :options="ENUMS.pipelineStatus" :value="pipeline.status" label />
          </NDescriptionsItem>
          <NDescriptionsItem v-if="pipeline.plan" :label="t('base.props.plan')">
            {{ pipeline.plan.name }}
            <span v-if="pipeline.plan.ref" class="libci-mono">· {{ pipeline.plan.ref }}</span>
          </NDescriptionsItem>
          <NDescriptionsItem v-if="pipeline.gitRepo" :label="t('base.props.gitRepo')">
            <GitRepoDisplay :repo="pipeline.gitRepo" />
          </NDescriptionsItem>
          <NDescriptionsItem :label="t('base.props.stage')">
            <StageSteps v-if="stages.length" :stages="stages" />
            <span v-else class="libci-muted">—</span>
          </NDescriptionsItem>
          <NDescriptionsItem v-if="pipeline.startedAt" :label="t('entity.pipeline.props.startedAt.label')">
            <RelativeTime :value="pipeline.startedAt" live />
          </NDescriptionsItem>
          <NDescriptionsItem v-if="pipeline.startedAt || pipeline.completedAt" :label="t('base.props.duration')">
            {{ durationText }}
          </NDescriptionsItem>
          <NDescriptionsItem v-if="pipeline.failureReason" :label="t('entity.pipeline.props.failureReason.label')">
            <span class="libci-pipeline-pop__reason">{{ pipeline.failureReason }}</span>
          </NDescriptionsItem>
        </DescGroup>
      </div>
    </NPopover>
  </span>
  <span v-else class="libci-muted">—</span>
</template>

<style scoped>
.libci-pipeline-display {
  align-items: flex-start;
  display: inline-flex;
  line-height: 20px;
  min-width: 0;
  max-width: 100%;
  vertical-align: top;
}

.libci-pipeline-display__trigger {
  align-items: flex-start;
  cursor: default;
  display: inline-flex;
  gap: var(--space-6);
  min-width: 0;
}

.libci-pipeline-display__ref {
  flex-shrink: 0;
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-sm);
  white-space: nowrap;
}
</style>

<!-- NPopover teleports to body, so scoped styles do not apply: global styles + libci- prefix -->
<style>
.libci-pipeline-pop {
  min-width: 260px;
}

.libci-pipeline-pop__title {
  font-size: var(--text-md);
  font-weight: 600;
  min-width: 0;
}

.libci-pipeline-pop__reason {
  color: var(--libci-color-danger);
  overflow-wrap: anywhere;
}
</style>
