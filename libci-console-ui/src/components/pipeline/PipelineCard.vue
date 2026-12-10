<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { useDeadlineTick } from "@/shared/composables/useDeadlineTick";
import { missingContextError } from "@/shared/http/error";
import { durationNextChangeAt } from "@/shared/utils/time";
import type { PipelineStub, PipelineVO, StageStatus } from "@/api/schema";
import type { AccessDecision } from "@/domain/permission";
import { higherPermissionDecision } from "@/domain/permission";
import { computed, onUnmounted, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideCalendar from "~icons/lucide/calendar";
import IconLucideChevronsRight from "~icons/lucide/chevrons-right";
import IconLucideFolderGit2 from "~icons/lucide/folder-git-2";
import IconLucideLoader from "~icons/lucide/loader";
import IconLucideTimer from "~icons/lucide/timer";
import IconLucideXCircle from "~icons/lucide/x-circle";
import IconTdesignReplay from "~icons/tdesign/replay";
import { GitReposApi, PipelinesApi } from "@/api";
import { usePipelineCancel, useProjectScope } from "@/composables";
import { useMutation } from "@/shared/composables/useMutation";
import { ENUMS, pipelineStatusMeta } from "@/components/meta/enums";
import { refLabelOf } from "@/domain/git-ref";
import { refIconOf } from "@/components/meta/gitRef";
import { isPipelineActive, isPipelineTerminal, pipelineDurationText } from "@/domain/pipeline";
import { pipelineCancelDecision, pipelineRerunDecision } from "@/components/meta/pipeline";
import { ProjScope } from "@/domain/project-scopes";
import { STATUS_COLORS } from "@/shared/utils/statusColors";

const props = defineProps<{
  pipeline: PipelineVO;
  isNew?: boolean;
  readonly?: boolean;
}>();

const emit = defineEmits<{
  (e: "updated"): void;
  (e: "select"): void;
  /** Carries the stub of the new run, so the list can offer the way to it. */
  (e: "rerun", stub: PipelineStub | undefined): void;
}>();

const { t } = useI18n();

const project = useProjectScope();

const plan = computed(() => props.pipeline.plan);
const statusItem = computed(() => ENUMS.pipelineStatus[props.pipeline.status ?? "created"]);
const statusColor = computed(() => statusItem.value?.color ?? STATUS_COLORS.neutral);
const statusLabel = computed(() => statusItem.value?.label?.() ?? props.pipeline.status);
const isActive = computed(() => isPipelineActive(props.pipeline.status));

const justFlipped = ref(false);
let flipTimer: number | undefined;
watch(
  () => props.pipeline.status,
  () => {
    justFlipped.value = true;
    if (flipTimer) {
      window.clearTimeout(flipTimer);
    }
    flipTimer = window.setTimeout(() => {
      justFlipped.value = false;
    }, 700);
  },
);
onUnmounted(() => {
  if (flipTimer) {
    window.clearTimeout(flipTimer);
  }
});

const repoLabel = computed(() => props.pipeline.gitRepo?.path || props.pipeline.gitRepo?.name || "");

const graphStages = computed(() => {
  const stages = plan.value?.stages ?? [];
  const stateList = props.pipeline.stageStates;
  if (!stateList?.length) {
    return stages.map(s => ({ name: s.name ?? "", slug: s.slug ?? "", iid: s.iid ?? 0 }));
  }
  const statusByIid = new Map(stateList.map(s => [s.iid, s.status]));
  return stages.map(s => ({
    name: s.name ?? "",
    slug: s.slug ?? "",
    iid: s.iid ?? 0,
    status: (statusByIid.get(s.iid) as StageStatus) ?? null,
  }));
});

const durationNow = useDeadlineTick({
  enabled: () => isPipelineActive(props.pipeline.status),
  nextAt: nowMs => durationNextChangeAt(props.pipeline.startedAt ?? props.pipeline.createdAt, nowMs),
});

const durationText = computed(() => pipelineDurationText(props.pipeline, durationNow.value));

const manageCode = ProjScope.PipelineManage;
const isTerminal = computed(() => isPipelineTerminal(props.pipeline.status));
// PipelineVO carries a GitRepoLiteVO without `archived`; fetch the repo before gating rerun/cancel.
const repoArchived = ref(false);
watch(
  () => props.pipeline.gitRepo?.id,
  (id, _oldId, onCleanup) => {
    let stale = false;
    onCleanup(() => {
      stale = true;
    });
    repoArchived.value = false;
    if (id == null) {
      return;
    }
    void GitReposApi.find({ repoId: String(id) })
      .then(fresh => {
        if (!stale) {
          repoArchived.value = fresh.archived === true;
        }
      })
      .catch(() => {
        if (!stale) {
          repoArchived.value = false;
        }
      });
  },
  { immediate: true },
);
const canManage = computed<AccessDecision>(() =>
  props.readonly || project.brief?.archived || repoArchived.value
    ? t("base.status.archivedReadonly")
    : higherPermissionDecision(project.can(manageCode), t("base.action.higherPermission.tooltip")),
);

function rerunDecision(): AccessDecision {
  return pipelineRerunDecision(props.pipeline.status, canManage.value);
}

function cancelDecision(): AccessDecision {
  return pipelineCancelDecision(props.pipeline.status, canManage.value);
}

// Not "updated": this card's run is terminal and stays as it is, the new run is a different row.
const rerunMutation = useMutation<void, PipelineStub | undefined>(
  async () => {
    const id = props.pipeline.id;
    if (id == null) {
      throw missingContextError("pipeline rerun: missing pipeline id");
    }
    return await PipelinesApi.rerun({ id });
  },
  { onSuccess: stub => emit("rerun", stub) },
);
const { cancel: cancelPipeline } = usePipelineCancel();
const cancelMutation = useMutation<void, void>(
  async () => {
    const id = props.pipeline.id;
    if (id == null) {
      throw missingContextError("pipeline cancel: missing pipeline id");
    }
    await cancelPipeline(id);
  },
  { onSuccess: () => emit("updated") },
);

function rerunAction() {
  return rerunMutation.run();
}

function cancelAction() {
  return cancelMutation.run();
}

const statusIcon = computed(() => {
  // A freshly created card is still waiting to start: keep the spinner here instead of the shared
  // static "created" glyph, but every other status stays registered in one place.
  if (props.pipeline.status === "created") {
    return IconLucideLoader;
  }
  return pipelineStatusMeta(props.pipeline.status ?? "created")?.icon ?? IconLucideLoader;
});
</script>

<template>
  <div
    :class="{ 'is-flipped': justFlipped, 'is-new': isNew }"
    :style="{ '--rail': statusColor }"
    class="libci-pipeline-card"
    @click="emit('select')"
  >
    <span class="libci-pipeline-card__rail" />

    <div class="libci-pipeline-card__status">
      <Chip :class="{ 'is-active': isActive }" :color="statusColor" size="medium">
        <template #prefix>
          <component :is="statusIcon" :class="{ 'libci-status-spin': isActive }" :size="15" />
        </template>
        {{ statusLabel }}
      </Chip>
    </div>

    <div class="libci-pipeline-card__id-col">
      <NButton
        :aria-label="t('entity.pipeline.action.view.label', { iid: pipeline.iid })"
        class="libci-pipeline-card__id libci-truncate"
        text
        @click.stop="emit('select')"
      >
        #{{ pipeline.iid }}
      </NButton>
    </div>

    <span class="libci-pipeline-card__triggerer">
      <ActorTag :identity="pipeline.triggeredBy" :name="pipeline.triggeredByName" :size="24" />
    </span>

    <div class="libci-pipeline-card__commit">
      <div class="libci-pipeline-card__commit-line">
        <CommitShaDisplay :sha="plan?.commitSha" />
        <span v-if="plan?.commitTitle" :title="plan.commitTitle" class="libci-pipeline-card__message libci-truncate">{{
          plan.commitTitle
        }}</span>
      </div>
      <div class="libci-pipeline-card__commit-line">
        <Chip v-if="repoLabel" :icon="IconLucideFolderGit2" :title="repoLabel" size="tiny">
          {{ repoLabel }}
        </Chip>
        <Chip v-if="plan?.ref" :icon="refIconOf(plan?.ref)" :title="plan.ref" size="tiny">
          {{ refLabelOf(plan?.ref) }}
        </Chip>
      </div>
    </div>

    <div class="libci-pipeline-card__stages">
      <StageMiniGraph :stages="graphStages" />
    </div>

    <div class="libci-pipeline-card__time">
      <div class="libci-meta-row">
        <IconLucideTimer :size="12" class="libci-pipeline-card__time-icon" />
        <span class="libci-pipeline-card__duration">{{ durationText }}</span>
      </div>
      <div class="libci-meta-row">
        <IconLucideCalendar :size="12" class="libci-pipeline-card__time-icon" />
        <RelativeTime :value="pipeline.startedAt || pipeline.createdAt" live />
      </div>
    </div>

    <div class="libci-pipeline-card__actions">
      <ActionButton
        v-if="isTerminal"
        :access-decision="() => rerunDecision()"
        :action="rerunAction"
        :can="manageCode"
        :confirm-title="t('entity.pipeline.action.rerun.confirm')"
        :icon="IconTdesignReplay"
        :tooltip="t('entity.pipeline.action.rerun.tooltip')"
        confirm
        quiet
        size="small"
        tone="teal"
      />
      <ActionButton
        v-if="!isTerminal"
        :access-decision="() => cancelDecision()"
        :action="cancelAction"
        :can="manageCode"
        :confirm-title="t('entity.pipeline.action.cancel.confirm')"
        :icon="IconLucideXCircle"
        :tooltip="t('base.action.cancel.label')"
        confirm
        quiet
        size="small"
        tone="danger"
      />
    </div>

    <NButton
      :aria-label="t('entity.pipeline.action.view.tooltip')"
      :title="t('entity.pipeline.action.view.tooltip')"
      class="libci-pipeline-card__enter"
      quaternary
      @click.stop="emit('select')"
    >
      <IconLucideChevronsRight :size="18" />
    </NButton>
  </div>
</template>

<style scoped>
.libci-pipeline-card {
  display: flex;
  align-items: center;
  gap: 0;
  height: 68px;
  padding: 0;
  background: var(--libci-color-surface-bg);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-md);
  overflow: hidden;
  cursor: pointer;
  transition:
    border-color var(--transition-fast),
    box-shadow var(--transition-fast);
}

.libci-pipeline-card:hover {
  border-color: var(--libci-color-border-hover);
  box-shadow: var(--libci-color-shadow-md);
}

.libci-pipeline-card__rail {
  flex: 0 0 3px;
  align-self: stretch;
  background: linear-gradient(
    180deg,
    color-mix(in srgb, var(--rail) 65%, transparent),
    color-mix(in srgb, var(--rail) 40%, transparent)
  );
  border-radius: var(--radius-xs);
}

.libci-pipeline-card__status {
  flex: 0 0 auto;
  min-width: 110px;
  padding: 0 var(--space-md);
  display: flex;
  align-items: center;
}

.libci-pipeline-card__id-col {
  flex: 0 0 68px;
  display: inline-flex;
  align-items: center;
  gap: var(--space-6);
  min-width: 0;
}

.libci-pipeline-card__enter {
  flex: 0 0 40px;
  align-self: stretch;
  height: auto;
  padding: 0;
  border-radius: 0;
  border-left: 1px solid var(--libci-color-border);
  color: var(--libci-color-text-tertiary);
  transition:
    color 0.12s,
    background 0.12s;
}

.libci-pipeline-card__enter:hover {
  color: var(--libci-color-primary);
  background: var(--libci-color-bg-hover);
}

.libci-pipeline-card__triggerer {
  flex: 0 0 128px;
  display: inline-flex;
  align-items: center;
  gap: var(--space-6);
  min-width: 0;
  overflow: hidden;
}

.libci-pipeline-card__commit {
  flex: 1 1 0%;
  min-width: 0;
  max-width: 420px;
  padding: 0 var(--space-md);
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 3px;
}

.libci-pipeline-card__stages {
  flex: 1 1 auto;
  padding: 0 var(--space-md);
  min-width: 0;
  overflow: hidden;
}

.libci-pipeline-card__time {
  flex: 0 0 120px;
  padding: 0 var(--space-md);
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 3px;
  font-variant-numeric: tabular-nums;
}

.libci-pipeline-card__actions {
  flex: 0 0 64px;
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
  padding: 0 var(--space-md);
}

.libci-pipeline-card__id {
  height: auto;
  padding: 0;
  font-weight: 600;
  font-size: var(--text-base);
  font-variant-numeric: tabular-nums;
  color: var(--libci-color-text-primary);
}

.libci-pipeline-card__id:hover {
  color: var(--libci-color-primary);
}

.libci-pipeline-card__commit-line {
  display: flex;
  align-items: center;
  gap: var(--space-6);
  min-width: 0;
  overflow: hidden;
}

.libci-pipeline-card__message {
  font-size: var(--text-sm);
  color: var(--libci-color-text-secondary);
}

.libci-pipeline-card__time-icon {
  flex-shrink: 0;
  color: var(--libci-color-text-tertiary);
}

.libci-pipeline-card__duration {
  font-size: var(--text-sm);
  font-weight: 500;
  color: var(--libci-color-text-secondary);
}

.libci-pipeline-card.is-new {
  animation: libci-pipeline-enter 0.5s ease;
}

@keyframes libci-pipeline-enter {
  from {
    opacity: 0;
    transform: translateY(-10px);
    background: var(--libci-color-primary-soft);
  }

  to {
    opacity: 1;
    transform: translateY(0);
    background: transparent;
  }
}
</style>
