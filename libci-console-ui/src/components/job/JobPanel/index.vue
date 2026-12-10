<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { PaginationRenderLabel } from "naive-ui";
import type { Component } from "vue";
import { computed, h, ref, watch } from "vue";
import type { JobArtifactVO, JobAttemptLiteVO, JobPlanVO, JobSpec, JobVarVO, JobVO } from "@/api/schema";
import type { AccessDecision } from "@/domain/permission";
import { higherPermissionDecision } from "@/domain/permission";
import type { AttemptState } from "@/domain/pipeline";
import {
  isJobAttemptTerminal,
  jobAttemptDurationText,
  mergeLiveAttempt,
  resolveFollowedLogAttempt,
} from "@/domain/pipeline";
import type { AppError } from "@/shared/contract";
import { useI18n } from "vue-i18n";
import IconLucideAlignJustify from "~icons/lucide/align-justify";
import IconLucideList from "~icons/lucide/list";
import IconLucidePackage from "~icons/lucide/package";
import IconLucidePlay from "~icons/lucide/play";
import IconLucideBan from "~icons/lucide/ban";
import IconTdesignFileJson from "~icons/tdesign/file-json";
import IconTdesignFileYaml from "~icons/tdesign/file-yaml";
import { downloadArtifact, JobArtifactsApi, JobAttemptsApi, JobPlanApi } from "@/api";
import { useManualAction } from "@/composables";
import { useFeedback } from "@/shared/composables/useFeedback";
import { STATUS_COLORS } from "@/shared/utils/statusColors";
import { useTraceSourceMemo } from "@/composables/useTraceSourceMemo";
import { ENUMS, PIPELINE_STATUS_ICON } from "@/components/meta/enums";
import { jobTraceSource } from "@/domain/job-trace-source";
import { jobStatusAnimClass } from "@/components/meta/pipeline";
import LoadingBars from "@/shared/components/ui/LoadingBars.vue";
import { normalizeError } from "@/shared/http/error";
import JobArtifactList from "../JobArtifactList.vue";
import type { JobPanelPorts } from "./ports";
import JobActions from "./JobActions.vue";
import JobAttemptCard from "./JobAttemptCard.vue";
import JobDetailView from "./JobDetailView.vue";
import JobLifecycleView from "./JobLifecycleView.vue";
import JobSpecView from "./JobSpecView.vue";
import JobVarsView from "./JobVarsView.vue";

const props = withDefaults(
  defineProps<{
    job: JobVO | null;
    closable?: boolean;
    readonly?: boolean;
    showManualActions?: boolean;
    hideHeadIdentity?: boolean;
    ports?: JobPanelPorts;
  }>(),
  { closable: false, readonly: false, showManualActions: true, hideHeadIdentity: false, ports: undefined },
);

const emit = defineEmits<{
  (e: "close"): void;
  (e: "changed"): void;
}>();

const { t } = useI18n();
const feedback = useFeedback();

function requestPlan(id: number): Promise<JobPlanVO> {
  return props.ports?.loaders?.plan?.(id) ?? JobPlanApi.plan({ id });
}

function requestVars(id: number): Promise<JobVarVO[]> {
  return props.ports?.loaders?.vars?.(id) ?? JobPlanApi.vars({ id });
}

function requestAttempts(jobId: number): Promise<JobAttemptLiteVO[]> {
  return props.ports?.loaders?.attempts?.(jobId) ?? JobAttemptsApi.list({ jobId });
}

function requestArtifacts(jobId: number, attempt: number): Promise<JobArtifactVO[]> {
  return props.ports?.loaders?.artifacts?.(jobId, attempt) ?? JobArtifactsApi.list({ jobId, attempt });
}

function downloadArtifactFor(artifact: JobArtifactVO): Promise<void> {
  return props.ports?.downloadArtifact?.(artifact) ?? downloadArtifact(artifact);
}

const plan = ref<JobPlanVO | null>(null);
const planLoading = ref(false);
const planError = ref<AppError | null>(null);
const artifacts = ref<JobArtifactVO[]>([]);
const artifactsError = ref<AppError | null>(null);

// Every loader below owns a sequence: a job/attempt switch starts a new one, and the previous response must not paint.
let planLoadSeq = 0;

async function loadPlan(id: number) {
  const seq = ++planLoadSeq;
  planLoading.value = true;
  planError.value = null;
  try {
    const data = await requestPlan(id);
    if (seq !== planLoadSeq || props.job?.id !== id) {
      return;
    }
    plan.value = data;
  } catch (e) {
    if (seq !== planLoadSeq) {
      return;
    }
    plan.value = null;
    planError.value = normalizeError(e);
  } finally {
    if (seq === planLoadSeq) {
      planLoading.value = false;
    }
  }
}

const vars = ref<JobVarVO[]>([]);
const varsLoading = ref(false);
const varsError = ref<AppError | null>(null);
let varsLoadedFor: number | null = null;

let varsLoadSeq = 0;

async function loadVars(id: number) {
  const seq = ++varsLoadSeq;
  varsLoading.value = true;
  varsError.value = null;
  try {
    const list = await requestVars(id);
    // A job switch during the request must not paint the previous job's variables.
    if (seq !== varsLoadSeq || props.job?.id !== id) {
      return;
    }
    vars.value = list;
    varsLoadedFor = id;
  } catch (e) {
    if (seq !== varsLoadSeq) {
      return;
    }
    vars.value = [];
    varsError.value = normalizeError(e);
  } finally {
    if (seq === varsLoadSeq) {
      varsLoading.value = false;
    }
  }
}

let artifactsLoadSeq = 0;

async function loadArtifacts(id: number, attempt: number) {
  const seq = ++artifactsLoadSeq;
  artifactsError.value = null;
  try {
    const list = await requestArtifacts(id, attempt);
    // Both the job and the attempt can change while the request is in flight.
    if (seq !== artifactsLoadSeq || props.job?.id !== id) {
      return;
    }
    artifacts.value = list;
  } catch (e) {
    if (seq !== artifactsLoadSeq) {
      return;
    }
    artifacts.value = [];
    artifactsError.value = normalizeError(e);
  }
}

const attemptList = ref<AttemptState[]>([]);
const attemptsLoading = ref(false);
const attemptError = ref<AppError | null>(null);

type JobTab = "info" | "detail" | "vars" | "log" | "spec";
const jobTab = ref<JobTab>("info");
const logAttempt = ref(1);

// Must stay memoized: a fresh source instance per realtime merge retriggers the log viewer's watcher and reconnects SSE.
const traceSource = useTraceSourceMemo(
  computed(() => props.job?.id),
  logAttempt,
  (id, attempt) => (props.ports?.traceSource ?? jobTraceSource)(id, attempt),
);
const logFileName = computed(() => `${props.job?.jobPlan?.name || "job"}-attempt-${logAttempt.value}`);

const bodyEl = ref<HTMLElement | null>(null);

watch(
  () => props.job?.id,
  async id => {
    jobTab.value = "info";
    logAttempt.value = props.job?.latestAttempt?.attempt ?? 1;
    plan.value = null;
    planError.value = null;
    vars.value = [];
    varsError.value = null;
    varsLoadedFor = null;
    attemptList.value = [];
    attemptError.value = null;
    artifacts.value = [];
    artifactsError.value = null;
    if (bodyEl.value) {
      bodyEl.value.scrollTop = 0;
    }
    if (!id) {
      return;
    }

    await loadPlan(id);
    if (props.job?.id !== id) {
      return;
    }

    await loadAttempts(id);
    if (props.job?.id !== id) {
      return;
    }

    const attempt = props.job?.latestAttempt?.attempt;
    if (attempt != null) {
      await loadArtifacts(id, attempt);
    }
  },
  { immediate: true },
);

watch(jobTab, tab => {
  const id = props.job?.id;
  if (tab !== "vars" || id == null || varsLoadedFor === id) {
    return;
  }
  void loadVars(id);
});

const liveAttempt = computed<AttemptState | null>(() => {
  const a = props.job?.latestAttempt;
  if (!a || a.attempt == null || !a.status) {
    return null;
  }
  return {
    attempt: a.attempt,
    status: a.status,
    startedAt: a.startedAt,
    completedAt: a.completedAt,
    exitCode: a.exitCode,
  };
});
const attemptsView = computed(() => mergeLiveAttempt(attemptList.value, liveAttempt.value));

const currentAttemptStatus = computed(
  () => attemptsView.value.find(item => item.attempt === logAttempt.value)?.status ?? null,
);

type PaginationLabelInfo = Parameters<PaginationRenderLabel>[0];

function attemptPaginationLabel(info: PaginationLabelInfo) {
  if (info.type === "page") {
    const num = attemptList.value.length - info.node + 1;
    return h("span", { style: "font-variant-numeric:tabular-nums" }, `#${num}`);
  }
  return undefined;
}

const attempt = computed(() => props.job?.latestAttempt ?? null);

let attemptsLoadedFor: number | null = null;

let attemptsLoadSeq = 0;

async function loadAttempts(id: number): Promise<void> {
  const seq = ++attemptsLoadSeq;
  attemptsLoading.value = true;
  attemptError.value = null;
  try {
    const list = await requestAttempts(id);
    if (seq !== attemptsLoadSeq || props.job?.id !== id) {
      return;
    }
    attemptList.value = (list as JobAttemptLiteVO[])
      .filter((a): a is JobAttemptLiteVO & { attempt: number } => a.attempt != null)
      .slice()
      .sort((a, b) => b.attempt - a.attempt)
      .map(a => ({
        attempt: a.attempt,
        status: a.status ?? "created",
        startedAt: a.startedAt,
        completedAt: a.completedAt,
        exitCode: a.exitCode,
      }));
    attemptsLoadedFor = id;
  } catch (e) {
    if (seq !== attemptsLoadSeq) {
      return;
    }
    attemptList.value = [];
    attemptError.value = normalizeError(e);
  } finally {
    if (seq === attemptsLoadSeq) {
      attemptsLoading.value = false;
    }
  }
}

async function followLiveAttempt(attemptNo: number): Promise<void> {
  const id = props.job?.id;
  if (id == null || attemptsLoadedFor !== id) {
    return;
  }
  if (!attemptList.value.some(a => a.attempt === attemptNo)) {
    // Awaited so the attempt pager already contains the new number when the log switches to it.
    await loadAttempts(id);
    if (props.job?.id !== id) {
      return;
    }
  }
  logAttempt.value = resolveFollowedLogAttempt(logAttempt.value, attemptNo, jobTab.value === "log");
}

watch(
  () => liveAttempt.value?.attempt,
  attemptNo => {
    if (attemptNo != null) {
      void followLiveAttempt(attemptNo);
    }
  },
);

watch(
  () => liveAttempt.value?.status,
  status => {
    const id = props.job?.id;
    const attemptNo = liveAttempt.value?.attempt;
    if (id == null || attemptNo == null || !status || !isJobAttemptTerminal(status)) {
      return;
    }
    void loadArtifacts(id, attemptNo);
  },
);

function retryLoadAttempts(): Promise<unknown> {
  return props.job?.id != null ? loadAttempts(props.job.id) : Promise.resolve(false);
}

function retryLoadPlan(): Promise<unknown> {
  return props.job?.id != null ? loadPlan(props.job.id) : Promise.resolve(false);
}

function retryLoadVars(): Promise<unknown> {
  return props.job?.id != null ? loadVars(props.job.id) : Promise.resolve(false);
}

function retryLoadArtifacts(): Promise<unknown> {
  return props.job?.id != null
    ? loadArtifacts(props.job.id, props.job.latestAttempt?.attempt ?? 1)
    : Promise.resolve(false);
}

interface HeadBadge {
  color: string;
  label: () => string;
  icon?: Component;
  anim: string;
}

const headBadge = computed<HeadBadge | null>(() => {
  const a = attempt.value;
  if (!a || !a.status) {
    return null;
  }
  const item = ENUMS.jobAttemptStatus[a.status];
  return {
    color: item?.color ?? STATUS_COLORS.neutral,
    label: () => item?.label?.() ?? a.status,
    icon: PIPELINE_STATUS_ICON[a.status] ?? undefined,
    anim: jobStatusAnimClass(a.status),
  };
});

const now = useNow({ scheduler: cb => useIntervalFn(cb, 1000) });
const totalDuration = computed(() => {
  const a = attempt.value;
  if (!a) {
    return undefined;
  }
  const text = jobAttemptDurationText(a, now.value.getTime());
  return text === "—" ? undefined : text;
});

type SpecView = "visual" | "yaml" | "json";
const specViewMode = ref<SpecView>("visual");
const spec = computed<JobSpec | null>(() => plan.value?.spec ?? null);

const viewOptions = [
  { label: t("feat.projectJobs.action.viewVisual.label"), value: "visual" as const, icon: IconLucideAlignJustify },
  { label: "YAML", value: "yaml" as const, icon: IconTdesignFileYaml },
  { label: "JSON", value: "json" as const, icon: IconTdesignFileJson },
];

function setSpecView(key: SpecView): void {
  specViewMode.value = key;
}

/** Entry for callers that created a new attempt elsewhere; follows it once the live attempt arrives. */
function showLog(): void {
  jobTab.value = "log";
  logAttempt.value = liveAttempt.value?.attempt ?? logAttempt.value;
}

defineExpose({ showLog });

function reloadAttempts(): void {
  const id = props.job?.id;
  if (id != null) {
    void loadAttempts(id);
  }
}

const {
  waiting: waitingManual,
  actionable: manualActionable,
  confirm: confirmManual,
  reject: rejectManual,
} = useManualAction(() => props.job);

/** The CTA exists only for those who may use it; everyone else is told why it is inert. */
const manualDecision = computed<AccessDecision>(() =>
  props.readonly
    ? t("base.status.archivedReadonly")
    : higherPermissionDecision(manualActionable.value, t("base.action.higherPermission.tooltip")),
);

function onAttemptStarted(message: string): void {
  reloadAttempts();
  emit("changed");
  feedback.notify({
    kind: "success",
    message,
    action: { label: t("feat.projectJobs.action.viewLog.label"), run: showLog },
    ttl: 6000,
  });
}

function onAttemptStopped(message: string): void {
  reloadAttempts();
  emit("changed");
  feedback.message({ kind: "success", message });
}

/** A rejected gate usually means someone else moved the attempt first, so resync instead of showing a stale gate. */
function resyncAfterFailure(error: unknown): never {
  reloadAttempts();
  emit("changed");
  throw error;
}

function manualConfirm(): Promise<void> {
  return confirmManual()
    .then(() => onAttemptStarted(t("entity.job.feedback.run.success")))
    .catch(resyncAfterFailure);
}

function manualReject(): Promise<void> {
  return rejectManual()
    .then(() => onAttemptStopped(t("entity.job.feedback.reject.success")))
    .catch(resyncAfterFailure);
}
</script>

<template>
  <div v-if="job" class="libci-job-panel">
    <div class="libci-job-panel__head">
      <Chip v-if="headBadge" :color="headBadge.color" size="small">
        <template #prefix>
          <component :is="headBadge.icon" v-if="headBadge.icon" :class="headBadge.anim" :size="12" />
        </template>
        {{ headBadge.label() }}
      </Chip>
      <template v-if="!props.hideHeadIdentity">
        <span class="libci-job-panel__title libci-truncate">{{
          job.jobPlan?.name ?? t("feat.job.label.withId", { id: job.id })
        }}</span>
        <span v-if="job.iid != null" class="libci-job-panel__iid">#{{ job.iid }}</span>
      </template>
      <span v-if="totalDuration" class="libci-job-panel__head-duration">
        <IconLucideClock :size="12" />
        {{ totalDuration }}
      </span>
      <span class="libci-job-panel__head-spacer" />
      <JobActions
        :can-control="props.ports?.canControl"
        :cancel-action="props.ports?.actions?.cancel"
        :hide-cancel="waitingManual"
        :job="job"
        :readonly="props.readonly"
        :retry-action="props.ports?.actions?.retry"
        @cancelled="onAttemptStopped(t('entity.job.feedback.cancel.success'))"
        @retried="onAttemptStarted(t('entity.job.feedback.retry.success'))"
      />
      <NButton
        v-if="closable"
        :aria-label="t('base.action.close.label')"
        :title="t('base.action.close.label')"
        quaternary
        size="tiny"
        @click="emit('close')"
      >
        <template #icon>
          <IconLucideX :size="15" />
        </template>
      </NButton>
    </div>

    <div
      v-if="waitingManual && props.showManualActions"
      :style="{ '--libci-manual': ENUMS.jobAttemptStatus.manual.color }"
      class="libci-job-panel__manual"
    >
      <IconLucideClock :size="15" class="libci-status-pulse libci-job-panel__manual-icon" />
      <span class="libci-job-panel__manual-text" role="status">
        <strong>{{ t("entity.job.status.waitManualConfirm.label") }}</strong>
        <span class="libci-job-panel__manual-hint">{{ t("entity.job.action.manual.hint") }}</span>
      </span>
      <ActionButton
        :access-decision="manualDecision"
        :action="manualConfirm"
        :confirm-title="t('entity.job.action.run.confirm')"
        :icon="IconLucidePlay"
        :label="t('base.action.run.label')"
        confirm
        size="small"
        tone="emerald"
      />
      <ActionButton
        :access-decision="manualDecision"
        :action="manualReject"
        :confirm-title="t('entity.job.action.reject.confirm')"
        :icon="IconLucideBan"
        :label="t('base.action.reject.label')"
        confirm
        size="small"
        tone="warning"
      />
    </div>

    <div class="libci-job-panel__tabs">
      <NTabs v-model:value="jobTab" type="line">
        <NTab :tab="t('feat.projectJobs.tab.info')" name="info" />
        <NTab name="log">
          <template #default>
            <span class="libci-tab-label">
              {{ t("feat.projectJobs.section.log.label") }}
              <EnumDot
                v-if="currentAttemptStatus"
                :options="ENUMS.jobAttemptStatus"
                :size="6"
                :value="currentAttemptStatus"
              />
            </span>
          </template>
        </NTab>
        <NTab :tab="t('feat.projectJobs.tab.vars')" name="vars" />
        <NTab :tab="t('feat.projectJobs.tab.spec')" name="spec" />
        <NTab :tab="t('feat.projectJobs.tab.detail')" name="detail" />
        <template #suffix>
          <div class="libci-job-panel__head-actions">
            <NPagination
              v-if="jobTab === 'log' && attemptList.length"
              :label="attemptPaginationLabel"
              :page="attemptList.length - logAttempt + 1"
              :page-count="attemptList.length"
              class="libci-job-panel__attempt-pagination"
              size="medium"
              @update:page="(p: number) => (logAttempt = attemptList.length - p + 1)"
            />
            <LoadingBars v-if="attemptsLoading && attemptList.length" :size="16" />
            <SegmentedSwitcher
              v-if="jobTab === 'spec'"
              :model-value="specViewMode"
              :options="viewOptions"
              :show-label="false"
              @update:model-value="v => setSpecView(v as SpecView)"
            />
          </div>
        </template>
      </NTabs>
    </div>

    <div ref="bodyEl" class="libci-job-panel__body">
      <template v-if="jobTab === 'info'">
        <JobLifecycleView
          :job="job"
          :plan="plan"
          :plan-loading="planLoading"
          @view-log="
            (a: number) => {
              jobTab = 'log';
              logAttempt = a;
            }
          "
        />

        <div class="libci-job-panel__attempts">
          <div class="libci-job-panel__attempts-title">
            <IconLucideList :size="14" />
            {{ t("feat.projectJobs.section.historyAttempts.label") }}
          </div>
          <!-- Only the first load replaces the list; a refetch must not flash the history to "loading" -->
          <div v-if="attemptsLoading && !attemptList.length" class="libci-job-panel__loading">
            <WidgetState :message="t('cmp.state.loading')" kind="loading" />
          </div>
          <div v-else-if="attemptError" class="libci-job-panel__loading">
            <WidgetState :error="attemptError" :retry="retryLoadAttempts" kind="error" />
          </div>
          <div v-else-if="attemptList.length" class="libci-job-attempt-list">
            <JobAttemptCard
              v-for="a in attemptsView"
              :key="a.attempt"
              :attempt="a.attempt"
              :completed-at="a.completedAt"
              :exit-code="a.exitCode"
              :started-at="a.startedAt"
              :status="a.status"
              @switch-log="
                (n: number) => {
                  jobTab = 'log';
                  logAttempt = n;
                }
              "
            />
          </div>
          <div v-else class="libci-job-panel__empty">
            <WidgetState :message="t('entity.job.status.noAttempt.label')" kind="empty" />
          </div>
        </div>

        <div v-if="artifactsError" class="libci-job-panel__attempts">
          <div class="libci-job-panel__attempts-title">
            <IconLucidePackage :size="14" />
            {{ t("base.props.artifacts") }}
          </div>
          <div class="libci-job-panel__loading">
            <WidgetState :error="artifactsError" :retry="retryLoadArtifacts" kind="error" />
          </div>
        </div>
        <div v-else-if="artifacts.length" class="libci-job-panel__artifacts-wrap">
          <JobArtifactList :download="downloadArtifactFor" :items="artifacts" />
        </div>
      </template>

      <JobDetailView v-else-if="jobTab === 'detail'" :job="job" />

      <JobVarsView
        v-else-if="jobTab === 'vars'"
        :error="varsError"
        :loading="varsLoading"
        :retry="retryLoadVars"
        :vars="vars"
      />

      <LcTraceLogViewer
        v-else-if="jobTab === 'log' && traceSource"
        :log-file-name="logFileName"
        :source="traceSource"
      />

      <div v-else class="libci-job-spec-panel">
        <div v-if="planLoading" class="libci-job-spec-panel__loading">
          <WidgetState :message="t('cmp.state.loading')" kind="loading" />
        </div>

        <div v-else-if="planError" class="libci-job-spec-panel__loading">
          <WidgetState :error="planError" :retry="retryLoadPlan" kind="error" />
        </div>

        <template v-else-if="spec != null">
          <div class="libci-job-spec-panel__body libci-fill-col">
            <div class="libci-job-spec-panel__content">
              <JobSpecView v-if="specViewMode === 'visual'" :spec="spec" />
              <YamlView v-else-if="specViewMode === 'yaml'" :data="spec" />
              <JsonView v-else :data="spec" />
            </div>
          </div>
        </template>

        <div v-else class="libci-job-spec-panel__empty">
          <WidgetState :message="t('entity.jobSpec.empty.none')" kind="empty" />
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.libci-job-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}

.libci-job-panel__head {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  padding: var(--space-md);
  flex-shrink: 0;
}

.libci-job-panel__title {
  min-width: 0;
  font-weight: 600;
  font-size: var(--text-15);
}

.libci-job-panel__iid {
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
  font-variant-numeric: tabular-nums;
}

.libci-job-panel__head-spacer {
  flex: 1;
}

.libci-job-panel__head-duration {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
  font-variant-numeric: tabular-nums;
  flex-shrink: 0;
}

.libci-job-panel__tabs {
  flex-shrink: 0;
  padding: 0 var(--space-md);
  border-bottom: 1px solid var(--libci-color-border);
}

.libci-job-panel__manual {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  padding: var(--space-sm) var(--space-md);
  border-bottom: 1px solid var(--libci-color-border);
  background: color-mix(in srgb, var(--libci-manual) 10%, transparent);
}

/* The tint carries the waiting semantics; the copy stays at text contrast rather than the accent color. */
.libci-job-panel__manual-icon {
  flex-shrink: 0;
  color: var(--libci-manual);
}

.libci-job-panel__manual-text {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: var(--space-2);
  min-width: 0;
  font-size: var(--text-sm);
}

.libci-job-panel__manual-hint {
  font-size: var(--text-xs);
  color: var(--libci-color-text-tertiary);
}

.libci-job-panel__head-actions {
  /* The pagination and the segmented switcher swap by tab; one height keeps the tab bar from jumping. */
  --lc-head-control-size: 28px;

  display: flex;
  align-items: center;
  gap: var(--space-6);
}

/* Wrapper padding is the only chrome on the segmented: nudge it so pill + padding equals the shared size. */
.libci-job-panel__head-actions .libci-segmented {
  padding: var(--space-2);
  gap: var(--space-2);
}

.libci-job-panel__head-actions :deep(.libci-segmented__item.n-button) {
  height: calc(var(--lc-head-control-size) - 4px);
  padding: 0 var(--space-10);
}

/* Naive writes --n-item-size inline at runtime, so matching the shared size needs !important (spec-libci-ui 样式所有权). */
.libci-job-panel__attempt-pagination :deep(.n-pagination) {
  --n-item-size: var(--lc-head-control-size) !important;
}

.libci-job-panel__attempt-pagination {
  margin-right: var(--space-2);
}

/* Wider tabs: horizontal padding only, naive's vertical padding is kept so the tab height stays unchanged */
.libci-job-panel__tabs :deep(.n-tabs-tab) {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: var(--space-6);
  min-width: 65px;
  padding-inline: var(--space-10);
}

/* The status dot flows with the label, so the tab text stays centered without reserving outer space. */
.libci-job-panel__tabs .libci-tab-label {
  gap: var(--space-6);
}

.libci-job-panel__body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
}

.libci-job-panel__attempts {
  margin: var(--space-md) 0 var(--space-sm);
}

.libci-job-panel__attempts-title {
  display: flex;
  align-items: center;
  gap: var(--space-6);
  font-size: var(--text-base);
  font-weight: 600;
  margin-bottom: var(--space-sm);
  color: var(--libci-color-text-primary);
  padding: var(--space-md);
}

.libci-job-attempt-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-6);
  padding: 0 var(--space-md);
}

.libci-job-panel__artifacts-wrap {
  padding: 0 var(--space-md);
}

.libci-job-panel__loading,
.libci-job-panel__empty {
  text-align: center;
  color: var(--libci-color-text-tertiary);
  padding: var(--space-section) 0;
  font-size: var(--text-base);
}

.libci-job-spec-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}

.libci-job-spec-panel__content {
  flex: 1;
  min-height: 0;
  overflow: auto;
}

.libci-job-spec-panel__loading {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  padding: var(--space-md);
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-base);
}

.libci-job-spec-panel__empty {
  color: var(--libci-color-text-tertiary);
  padding: var(--space-section);
}
</style>
