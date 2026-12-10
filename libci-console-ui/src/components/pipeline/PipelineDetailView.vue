<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { JobVO, PipelinePlanVO, PipelineVO } from "@/api/schema";
import type { AccessDecision } from "@/domain/permission";
import { higherPermissionDecision } from "@/domain/permission";
import type { ActionHandler } from "@/shared/contract";
import type { Source } from "@/shared/source";
import { fromPromise } from "@/shared/source";
import { computed, onMounted, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import { GitReposApi, PipelinesApi } from "@/api";
import { usePipelineCancel, usePipelineRealtimeState, useProjectNav, useProjectScope } from "@/composables";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFetch } from "@/shared/composables/useFetch";
import { manualWaitingOf, mergeJobRows } from "@/domain/pipeline";
import { pipelineRerunNotice } from "@/components/meta/pipeline";
import { ProjScope } from "@/domain/project-scopes";

const props = defineProps<{
  pipelineId: number | null;
  backAction: ActionHandler;
  readonly?: boolean;
}>();

const { t } = useI18n();
const project = useProjectScope();
const feedback = useFeedback();
const { goPipeline } = useProjectNav();
const { cancel: cancelPipeline } = usePipelineCancel();

interface DetailData {
  pipeline: PipelineVO;
  jobs: JobVO[];
}

// pipelineId 为空时的占位空源，避免 useFetch 在 id 缺失时发起请求
const EMPTY_DETAIL_SOURCE: Source<DetailData> = fromPromise(Promise.resolve(null)) as unknown as Source<DetailData>;
const EMPTY_PLAN_SOURCE = fromPromise(Promise.resolve(null)) as unknown as Source<PipelinePlanVO>;

const detail = useFetch<DetailData>(() => {
  const id = props.pipelineId;
  if (id == null) {
    return EMPTY_DETAIL_SOURCE;
  }
  return fromPromise(
    Promise.all([PipelinesApi.find({ id }), PipelinesApi.jobs({ id })]).then(([pipeline, jobs]) => ({
      pipeline,
      jobs,
    })),
  );
});

const planFetch = useFetch<PipelinePlanVO>(
  () => {
    const id = props.pipelineId;
    if (id == null) {
      return EMPTY_PLAN_SOURCE;
    }
    return fromPromise(PipelinesApi.plan({ id }));
  },
  { errorsToCaller: true },
);

const { snapshotOf, mergePipelineSnapshot } = usePipelineRealtimeState(() => props.pipelineId);

watch(
  () => props.pipelineId,
  id => {
    if (id != null) {
      detail.run();
      planFetch.run();
    }
  },
);

onMounted(() => {
  if (props.pipelineId != null) {
    detail.run();
    planFetch.run();
  }
});

const isLoadingView = computed(() => detail.state.value.kind === "idle" || detail.state.value.kind === "loading");

const isErrorView = computed(() => detail.state.value.kind === "error" && detail.state.value.data === undefined);

const detailError = computed(() =>
  detail.state.value.kind === "error" && detail.state.value.data === undefined ? detail.state.value.error : null,
);

const pipeline = computed(() => detail.lastData.value?.pipeline);
// PipelineVO carries a GitRepoLiteVO without `archived`; fetch the repo before gating rerun/cancel/job actions.
const repoArchived = ref(false);
watch(
  () => pipeline.value?.gitRepo?.id,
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
);
const planLite = computed(() => pipeline.value?.plan);
const jobs = computed(() => detail.lastData.value?.jobs ?? []);
const planStages = computed(() => planFetch.lastData.value?.stages ?? []);
const relations = computed(() => planFetch.lastData.value?.relations ?? null);
const jobCount = computed(() => jobs.value.length);

const livePipeline = computed<PipelineVO | undefined>(() => {
  const p = pipeline.value;
  const pipelineId = props.pipelineId;
  return p && pipelineId != null ? mergePipelineSnapshot(p, snapshotOf(pipelineId)) : p;
});

const liveJobs = computed<JobVO[]>(() => {
  const pipelineId = props.pipelineId;
  if (pipelineId == null) {
    return jobs.value;
  }
  return mergeJobRows(jobs.value, snapshotOf);
});

const canManage = computed<AccessDecision>(() =>
  props.readonly || project.brief?.archived || repoArchived.value
    ? t("base.status.archivedReadonly")
    : higherPermissionDecision(project.can(ProjScope.PipelineManage), t("base.action.higherPermission.tooltip")),
);

/** Derived from `liveJobs`, so a gate opening or closing moves the indicator without a refetch. */
const manualWaitingCount = computed(() => manualWaitingOf(liveJobs.value).count);

// Rerun creates a new pipeline: the toast carries the way to it, and this page keeps showing the old run.
function rerunAction(): Promise<void> {
  const id = props.pipelineId;
  if (!id) {
    return Promise.resolve();
  }
  return PipelinesApi.rerun({ id }).then(stub => {
    feedback.notify(pipelineRerunNotice(stub?.pipelineId, goPipeline));
  });
}

function cancelAction(): Promise<void> {
  if (!props.pipelineId) {
    return Promise.resolve();
  }
  return cancelPipeline(props.pipelineId).then(() => void detail.run());
}

function reloadAction(): Promise<void> {
  return Promise.all([detail.run(), planFetch.run()]).then(() => undefined);
}

const selectedJobIid = ref<number>();
const selectedJob = computed(() => {
  if (selectedJobIid.value == null || !detail.lastData.value) {
    return null;
  }
  return liveJobs.value.find(j => j.iid === selectedJobIid.value) ?? null;
});

function selectJob(jobIid: number) {
  selectedJobIid.value = selectedJobIid.value === jobIid ? undefined : jobIid;
}

function closePanel() {
  selectedJobIid.value = undefined;
}
</script>

<template>
  <PipelineHeader
    v-if="livePipeline"
    :back-action="backAction"
    :can-manage="canManage"
    :cancel-action="cancelAction"
    :job-count="jobCount"
    :manual-waiting-count="manualWaitingCount"
    :pipeline="livePipeline"
    :plan-lite="planLite"
    :reload-action="reloadAction"
    :rerun-action="rerunAction"
  />

  <WidgetState v-if="isLoadingView" :message="t('cmp.state.loading')" center kind="loading" />
  <WidgetState v-else-if="isErrorView" :error="detailError" :retry="reloadAction" center kind="error" />

  <div v-else-if="pipeline" class="libci-viewport">
    <LcInlineError v-if="planFetch.error.value" :error="planFetch.error.value" :retry="planFetch.retry" />
    <div class="libci-pipeline-detail-view__swimlane-wrap">
      <PipelineDag :jobs="liveJobs" :relations="relations ?? null" :stages="planStages" @select-job="selectJob" />
    </div>

    <Transition name="panel-fade">
      <div v-if="selectedJob" class="libci-pipeline-detail-view__overlay" @click="closePanel" />
    </Transition>
    <Transition name="panel-slide">
      <div v-if="selectedJob" class="libci-pipeline-detail-view__panel">
        <!-- Never let a job action depend on the realtime channel alone: a silent refresh keeps the view in place. -->
        <JobPanel
          :job="selectedJob"
          :readonly="readonly || repoArchived"
          closable
          @changed="reloadAction"
          @close="closePanel"
        />
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.libci-pipeline-detail-view__loading {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--space-md);
  color: var(--libci-color-text-tertiary);
}

.libci-pipeline-detail-view__swimlane-wrap {
  flex: 1;
  min-height: 0;
  overflow: auto;
}

.libci-pipeline-detail-view__overlay {
  position: absolute;
  inset: 0;
  background: var(--libci-color-mask);
  z-index: 1;
}

.libci-pipeline-detail-view__panel {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  width: 480px;
  z-index: 2;
  background: var(--libci-color-surface-bg);
  border-left: 1px solid var(--libci-color-border);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.panel-fade-enter-active,
.panel-fade-leave-active {
  transition: opacity 0.25s ease;
}

.panel-fade-enter-from,
.panel-fade-leave-to {
  opacity: 0;
}

.panel-slide-enter-active,
.panel-slide-leave-active {
  transition: transform 0.28s ease;
}

.panel-slide-enter-from,
.panel-slide-leave-to {
  transform: translateX(100%);
}
</style>
