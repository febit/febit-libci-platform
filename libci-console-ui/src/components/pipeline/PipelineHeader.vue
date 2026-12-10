<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { PipelineVO } from "@/api/schema";
import type { AccessDecision } from "@/domain/permission";
import type { ActionHandler } from "@/shared/contract";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideArrowLeft from "~icons/lucide/arrow-left";
import IconLucideChevronDown from "~icons/lucide/chevron-down";
import IconLucideFolderGit2 from "~icons/lucide/folder-git-2";
import IconLucideLoader from "~icons/lucide/loader";
import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import IconLucideXCircle from "~icons/lucide/x-circle";
import IconTdesignReplay from "~icons/tdesign/replay";
import { ENUMS, PIPELINE_STATUS_ICON } from "@/components/meta/enums";
import { refLabelOf } from "@/domain/git-ref";
import { refIconOf } from "@/components/meta/gitRef";
import { isPipelineActive, isPipelineTerminal, pipelineDurationText, pipelineRag } from "@/domain/pipeline";
import { pipelineCancelDecision, pipelineRerunDecision, ragBorder } from "@/components/meta/pipeline";
import { ProjScope } from "@/domain/project-scopes";
import { STATUS_COLORS } from "@/shared/utils/statusColors";
import { formatDuration, formatExactTime } from "@/shared/utils/time";

const props = defineProps<{
  pipeline: PipelineVO;
  planLite?: import("@/api/schema").PipelinePlanLiteVO | null;
  jobCount?: number;
  /** Jobs waiting on a manual gate; orthogonal to `pipeline.status`, which keeps reporting running. */
  manualWaitingCount?: number;
  canManage: AccessDecision;
  rerunAction: ActionHandler;
  cancelAction: ActionHandler;
  reloadAction: ActionHandler;
  backAction: ActionHandler;
}>();

const { t } = useI18n();

const manageCode = ProjScope.PipelineManage;
const isTerminal = computed(() => isPipelineTerminal(props.pipeline.status));

function rerunDecision(): AccessDecision {
  return pipelineRerunDecision(props.pipeline.status, props.canManage);
}

function cancelDecision(): AccessDecision {
  return pipelineCancelDecision(props.pipeline.status, props.canManage);
}

const rag = computed(() => pipelineRag(props.pipeline.status));
const borderColor = computed(() => ragBorder(rag.value));

const detailId = useId();

const now = useNow({ scheduler: cb => useIntervalFn(cb, 1000) });
const durationText = computed(() => {
  if (isPipelineActive(props.pipeline.status)) {
    return pipelineDurationText(props.pipeline, now.value.getTime());
  }
  return props.pipeline.du ? formatDuration(props.pipeline.du) : "—";
});

const stageJobSummary = computed(() => {
  const stageText = t("entity.pipelinePlan.props.stageCount.label", { n: props.pipeline.stageCount });
  if (props.jobCount == null) {
    return stageText;
  }
  return `${stageText} · ${t("entity.pipelinePlan.props.jobCount.label", { n: props.jobCount })}`;
});

const statusBadge = computed(() => ENUMS.pipelineStatus[props.pipeline.status ?? "created"]);
// An unknown status must degrade, not throw: the table card already renders it as a plain badge.
const statusColor = computed(() => statusBadge.value?.color ?? STATUS_COLORS.neutral);
const statusLabel = computed(() => statusBadge.value?.label() ?? props.pipeline.status ?? "");
const statusIcon = computed(() => PIPELINE_STATUS_ICON[props.pipeline.status ?? "created"] ?? IconLucideLoader);

const manualWaitingColor = ENUMS.jobAttemptStatus.manual.color;
const manualWaitingIcon = PIPELINE_STATUS_ICON.manual;
const manualWaitingLabel = computed(() =>
  t("entity.pipeline.props.manualWaiting.desc", { n: props.manualWaitingCount ?? 0 }),
);

const repoName = computed(() => props.pipeline.gitRepo?.name ?? props.pipeline.gitRepo?.path ?? "");

const expanded = ref(false);

const toggleLabel = computed(() =>
  expanded.value ? t("base.action.collapse.label") : t("feat.projectPipelines.action.expand.label"),
);
</script>

<template>
  <div :style="{ '--libci-rag-border': borderColor }" class="libci-pipeline-header">
    <div class="libci-pipeline-header__bar">
      <span class="libci-pipeline-header__id-group">
        <Chip :color="statusColor" size="medium">
          <template #prefix>
            <component
              :is="statusIcon"
              :class="{ 'libci-status-spin': isPipelineActive(pipeline.status) }"
              :size="15"
            />
          </template>
          {{ statusLabel }}
        </Chip>
        <span class="libci-pipeline-header__iid">#{{ pipeline.iid }}</span>
        <Chip v-if="manualWaitingCount" :color="manualWaitingColor" :title="manualWaitingLabel" size="medium">
          <template #prefix>
            <component :is="manualWaitingIcon" :size="12" class="libci-status-pulse" />
          </template>
          {{ manualWaitingLabel }}
        </Chip>
      </span>
      <span class="libci-pipeline-header__spacer" />
      <!-- Not `:action`: leaving the page sends no request; `:action` would spin then flash a check. -->
      <ActionButton
        :icon="IconLucideArrowLeft"
        :tooltip="t('base.action.back.label')"
        size="small"
        tone="sky"
        @click="backAction"
      />
      <ActionButton
        :action="reloadAction"
        :icon="IconLucideRefreshCw"
        :tooltip="t('base.action.refresh.tooltip')"
        size="small"
        tone="sky"
      />
      <ActionButton
        v-if="isTerminal"
        :access-decision="() => rerunDecision()"
        :action="rerunAction"
        :can="manageCode"
        :confirm-title="t('entity.pipeline.action.rerun.confirm')"
        :icon="IconTdesignReplay"
        :tooltip="t('entity.pipeline.action.rerun.tooltip')"
        confirm
        size="small"
        tone="sky"
      />
      <ActionButton
        v-if="!isTerminal"
        :access-decision="() => cancelDecision()"
        :action="cancelAction"
        :can="manageCode"
        :confirm-title="t('entity.pipeline.action.cancel.confirm')"
        :icon="IconLucideXCircle"
        :tooltip="t('entity.pipeline.action.cancel.tooltip')"
        confirm
        size="small"
        tone="danger"
      />
    </div>

    <div class="libci-pipeline-header__title-row">
      <span class="libci-pipeline-header__title libci-truncate">{{
        planLite?.commitTitle || planLite?.entry || t("entity.pipelinePlan.props.title.label")
      }}</span>
    </div>

    <div class="libci-pipeline-header__source">
      <Chip v-if="repoName" :icon="IconLucideFolderGit2" :title="repoName">
        {{ repoName }}
      </Chip>
      <Chip v-if="planLite?.ref" :icon="refIconOf(planLite?.ref)" :title="planLite.ref">
        {{ refLabelOf(planLite?.ref) }}
      </Chip>
      <CommitShaDisplay :sha="planLite?.commitSha ?? null" />
    </div>

    <div class="libci-pipeline-header__meta-row">
      <!-- A11y: meta info must not be nested in interactive elements; expand/collapse stays a separate button
           linked via aria-expanded / aria-controls. -->
      <div class="libci-pipeline-header__meta-line">
        <span class="libci-pipeline-header__summary-main">
          <span v-if="pipeline.triggeredBy || pipeline.triggeredByName" class="libci-pipeline-header__trigger">
            {{ t("entity.pipeline.props.triggeredBy.prefix") }}
            <ActorTag :identity="pipeline.triggeredBy" :name="pipeline.triggeredByName" :size="18" />
          </span>
          <span class="libci-pipeline-header__meta">
            <span class="libci-pipeline-header__duration">{{ durationText }}</span>
            <span class="libci-pipeline-header__sep">·</span>
            <RelativeTime :value="pipeline.createdAt" live />
            <span class="libci-pipeline-header__sep">·</span>
            <span>{{ stageJobSummary }}</span>
          </span>
        </span>
        <NButton
          :aria-controls="detailId"
          :aria-expanded="expanded"
          class="libci-pipeline-header__toggle"
          quaternary
          @click="expanded = !expanded"
        >
          <span class="libci-pipeline-header__toggle-label">{{ toggleLabel }}</span>
          <IconLucideChevronDown
            :class="{ 'is-open': expanded }"
            :size="14"
            class="libci-pipeline-header__toggle-icon"
          />
        </NButton>
      </div>

      <Transition name="pipeline-hdr-detail">
        <div v-if="expanded" :id="detailId" class="libci-pipeline-header__detail">
          <div class="libci-pipeline-header__detail-row">
            <span class="libci-pipeline-header__detail-label">{{ t("entity.pipelinePlan.props.entry.label") }}</span>
            <CopyableText v-if="planLite?.entry" :value="planLite.entry" mono />
            <span v-else class="libci-pipeline-header__detail-empty">—</span>
          </div>
          <div class="libci-pipeline-header__detail-row">
            <span class="libci-pipeline-header__detail-label">{{ t("entity.pipeline.props.id.label") }}</span>
            <CopyableText :value="String(pipeline.id)" mono />
          </div>
          <div class="libci-pipeline-header__detail-row">
            <span class="libci-pipeline-header__detail-label">{{ t("entity.pipeline.props.projectId.label") }}</span>
            <CopyableText :value="String(pipeline.projectId)" mono />
          </div>
          <div class="libci-pipeline-header__detail-row">
            <span class="libci-pipeline-header__detail-label">{{ t("entity.pipelinePlan.props.id.label") }}</span>
            <CopyableText :value="String(pipeline.planId)" mono />
          </div>
          <div class="libci-pipeline-header__detail-row">
            <span class="libci-pipeline-header__detail-label">{{ t("entity.pipeline.props.gitRepoId.label") }}</span>
            <CopyableText :value="String(pipeline.gitRepoId)" mono />
          </div>
          <div class="libci-pipeline-header__detail-row">
            <span class="libci-pipeline-header__detail-label">{{ t("base.props.createdAt") }}</span>
            <span class="libci-pipeline-header__detail-val">{{ formatExactTime(pipeline.createdAt) }}</span>
          </div>
          <div v-if="pipeline.updatedAt" class="libci-pipeline-header__detail-row">
            <span class="libci-pipeline-header__detail-label">{{ t("entity.pipeline.props.updatedAt.label") }}</span>
            <span class="libci-pipeline-header__detail-val">{{ formatExactTime(pipeline.updatedAt) }}</span>
          </div>
          <div v-if="pipeline.startedAt" class="libci-pipeline-header__detail-row">
            <span class="libci-pipeline-header__detail-label">{{ t("entity.pipeline.props.startedAt.label") }}</span>
            <span class="libci-pipeline-header__detail-val">{{ formatExactTime(pipeline.startedAt) }}</span>
          </div>
          <div v-if="pipeline.completedAt" class="libci-pipeline-header__detail-row">
            <span class="libci-pipeline-header__detail-label">{{ t("entity.pipeline.props.completedAt.label") }}</span>
            <span class="libci-pipeline-header__detail-val">{{ formatExactTime(pipeline.completedAt) }}</span>
          </div>
          <div v-if="pipeline.failureReason" class="libci-pipeline-header__detail-row">
            <span class="libci-pipeline-header__detail-label">{{
              t("entity.pipeline.props.failureReason.label")
            }}</span>
            <span class="libci-pipeline-header__detail-val libci-pipeline-header__fail">{{
              pipeline.failureReason
            }}</span>
          </div>
        </div>
      </Transition>
    </div>
  </div>
</template>

<style scoped>
.libci-pipeline-header {
  padding: var(--space-lg) var(--space-20) var(--space-10);
  border-bottom: 1px solid var(--libci-color-border);
  border-left: 4px solid var(--libci-rag-border);
}

.libci-pipeline-header__bar {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  margin-bottom: var(--space-xs);
}

.libci-pipeline-header__id-group {
  display: inline-flex;
  align-items: center;
  gap: var(--space-sm);
  min-width: 0;
}

.libci-pipeline-header__iid {
  font-weight: 600;
  font-size: var(--text-15);
  color: var(--libci-color-text-primary);
}

.libci-pipeline-header__spacer {
  flex: 1;
}

.libci-pipeline-header__title-row {
  display: flex;
  align-items: baseline;
  min-width: 0;
  margin-bottom: var(--space-xs);
}

.libci-pipeline-header__title {
  font-size: var(--text-md);
  font-weight: 500;
  color: var(--libci-color-text-primary);
}

.libci-pipeline-header__source {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--space-sm);
  margin-bottom: var(--space-xs);
  min-width: 0;
}

.libci-pipeline-header__meta-row {
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
  margin-bottom: var(--space-sm);
}

.libci-pipeline-header__meta-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-md);
  width: 100%;
}

.libci-pipeline-header__summary-main {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--space-xs) var(--space-md);
  min-width: 0;
}

.libci-pipeline-header__trigger {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
  white-space: nowrap;
}

.libci-pipeline-header__meta {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
  flex-wrap: wrap;
}

.libci-pipeline-header__duration {
  font-variant-numeric: tabular-nums;
}

.libci-pipeline-header__sep {
  margin: 0 var(--space-2);
}

.libci-pipeline-header__toggle {
  display: inline-flex;
  align-items: center;
  flex-shrink: 0;
  height: auto;
  padding: var(--space-2) var(--space-6);
  border: 0;
  border-radius: var(--radius-sm);
  background: none;
  color: var(--libci-color-text-tertiary);
  font: inherit;
  cursor: pointer;
}

/* NButton wraps default slot content in __content: spacing must target that wrapper, not the slot children */
.libci-pipeline-header__toggle :deep(.n-button__content) {
  gap: var(--space-2);
}

.libci-pipeline-header__toggle:hover {
  background: var(--libci-color-surface-muted);
  color: var(--libci-color-text-secondary);
}

.libci-pipeline-header__toggle-label {
  font-size: var(--text-sm);
}

.libci-pipeline-header__toggle-icon {
  transition: transform var(--transition-base) var(--ease-standard);
}

.libci-pipeline-header__toggle-icon.is-open {
  transform: rotate(180deg);
}

.libci-pipeline-header__detail {
  display: flex;
  flex-direction: column;
  gap: var(--space-6);
  padding: var(--space-sm) var(--space-10);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-md);
  background: var(--libci-color-bg-elevated);
}

.libci-pipeline-header__detail-row {
  display: flex;
  align-items: baseline;
  gap: var(--space-sm);
}

.libci-pipeline-header__detail-label {
  flex: 0 0 60px;
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
}

.libci-pipeline-header__detail-val {
  font-size: var(--text-sm);
  color: var(--libci-color-text-primary);
  word-break: break-all;
}

.libci-pipeline-header__detail-empty {
  color: var(--libci-color-text-tertiary);
}

.libci-pipeline-header__fail {
  color: var(--libci-color-danger);
}

.pipeline-hdr-detail-enter-active,
.pipeline-hdr-detail-leave-active {
  transition:
    opacity var(--transition-base) var(--ease-standard),
    transform var(--transition-base) var(--ease-standard);
}

.pipeline-hdr-detail-enter-from,
.pipeline-hdr-detail-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}
</style>
