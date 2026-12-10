<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitRepoLiteVO, ProjectVO, RunnerLiteVO } from "@/api/schema";
import type { AppError } from "@/shared/contract";
import type { PlanGroup, PlanItem, PlanState } from "@/components/ui/plan-list";
import { NButton } from "naive-ui";
import { computed, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideArchive from "~icons/lucide/archive";
import IconLucideTrash2 from "~icons/lucide/trash2";
import { ProjectGitReposApi, ProjectRunnersApi, ProjectsApi } from "@/api";
import { useBus } from "@/shared/composables/useBus";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFetch } from "@/shared/composables/useFetch";
import { normalizeError } from "@/shared/http/error";
import { fromPromise } from "@/shared/source";
import { logger } from "@/shared/utils/logger";
import LcStrictConfirmModal from "@/components/ui/LcStrictConfirmModal.vue";
import PlanList from "@/components/ui/PlanList.vue";
import LcFormDrawer from "@/shared/form/LcFormDrawer.vue";

defineOptions({ name: "ProjectLifecycleDrawer" });

type Mode = "archive" | "delete";
type StepKey = "acknowledge" | "finalize";
type StepStatus = "pending" | "running" | "done" | "failed";

const props = defineProps<{
  project: ProjectVO | null;
  mode: Mode;
}>();
const emit = defineEmits<{ (e: "completed", mode: Mode): void }>();
const show = defineModel<boolean>("show", { required: true });

const { t } = useI18n();
const { message, modal } = useFeedback();
const bus = useBus();

const projectId = computed(() => props.project?.id ?? 0);
const fullPath = computed(() => props.project?.fullPath ?? "");
const reposFetch = useFetch<GitRepoLiteVO[]>(
  () => fromPromise(ProjectGitReposApi.list({ projectId: projectId.value, body: {} })),
  { immediate: false, errorsToCaller: true },
);
const runnersFetch = useFetch<RunnerLiteVO[]>(
  () => fromPromise(ProjectRunnersApi.list({ projectId: projectId.value, body: {} })),
  { immediate: false, errorsToCaller: true },
);
const repos = computed(() => reposFetch.lastData.value ?? []);
const runners = computed(() => runnersFetch.lastData.value ?? []);
const preflightLoading = computed(() => reposFetch.loading.value || runnersFetch.loading.value);
const preflightFailed = computed(() => Boolean(reposFetch.error.value || runnersFetch.error.value));

async function loadPreflight(): Promise<void> {
  await Promise.all([reposFetch.run(), runnersFetch.run()]);
}

const stepStates = ref<Record<StepKey, StepStatus>>({ acknowledge: "pending", finalize: "pending" });
const running = ref(false);
const finished = ref(false);
const showStrictConfirm = ref(false);
const error = ref<{ step: StepKey; label: string; error: AppError } | null>(null);
let sessionSeq = 0;
let pendingActionSeq: number | null = null;

const ackState = computed<PlanState>(() => stepStates.value.acknowledge);
const canAcknowledge = computed(
  () =>
    props.project != null
    && !running.value
    && !finished.value
    && !error.value
    && !preflightLoading.value
    && !preflightFailed.value
    && stepStates.value.acknowledge !== "done",
);
const canFinalize = computed(
  () =>
    props.project != null
    && stepStates.value.acknowledge === "done"
    && !running.value
    && !finished.value
    && !error.value,
);

function tKey(key: string): string {
  return `feat.projectSettings.lifecycle.${key}`;
}

function actionLabel(): string {
  return props.mode === "archive" ? t("entity.project.action.archive.label") : t("entity.project.action.delete.label");
}

function successLabel(): string {
  return props.mode === "archive"
    ? t("entity.project.feedback.archived.title")
    : t("entity.project.feedback.deleted.title");
}

function finalStateLabel(state: StepStatus): string {
  const group = props.mode === "archive" ? "finalArchive" : "finalDelete";
  return t(tKey(`task.${group}.${state}`));
}

function itemStateLabel(state: PlanState): string {
  if (state === "running") {
    return t(tKey("task.running"));
  }
  if (state === "failed") {
    return t(tKey("task.failed"));
  }
  return t(tKey(state === "done" ? "task.done" : "task.pending"));
}

function createItem(id: string, label: string, data?: unknown): PlanItem {
  return { id, label, state: ackState.value, stateLabel: itemStateLabel(ackState.value), data };
}

function repoData(item: PlanItem): GitRepoLiteVO {
  return item.data as GitRepoLiteVO;
}

function runnerData(item: PlanItem): RunnerLiteVO {
  return item.data as RunnerLiteVO;
}

const planGroups = computed<PlanGroup[]>(() => [
  {
    key: "repos",
    title: t(tKey("check.repos.title")),
    action: t(tKey("check.repos.action")),
    state: ackState.value,
    items: repos.value.map(repo => createItem(`repo-${repo.id}`, repo.path, repo)),
    emptyText: t(tKey("check.repos.empty")),
    loading: reposFetch.loading.value,
    error: reposFetch.error.value,
    retry: reposFetch.retry,
  },
  {
    key: "runners",
    title: t(tKey("check.runners.title")),
    action: t(tKey(props.mode === "archive" ? "check.runners.archiveAction" : "check.runners.action")),
    state: ackState.value,
    items: runners.value.map(runner => createItem(`runner-${runner.id}`, runner.name ?? String(runner.id), runner)),
    emptyText: t(tKey("check.runners.empty")),
    loading: runnersFetch.loading.value,
    error: runnersFetch.error.value,
    retry: runnersFetch.retry,
  },
  {
    key: "identity",
    title: t(tKey("check.identity.title")),
    action: t(tKey("check.identity.action")),
    state: ackState.value,
    items: [
      createItem("credentials", t(tKey("check.identity.credentials"))),
      createItem("subscriptions", t(tKey("check.identity.subscriptions"))),
    ],
    emptyText: "",
  },
]);

const planFinalTask = computed<PlanItem>(() => ({
  id: "finalize",
  label: actionLabel(),
  state: stepStates.value.finalize,
  stateLabel: finalStateLabel(stepStates.value.finalize),
}));
const doneCount = computed(
  () =>
    planGroups.value.reduce((total, group) => total + group.items.filter(item => item.state === "done").length, 0)
    + (stepStates.value.finalize === "done" ? 1 : 0),
);
const totalCount = computed(() => planGroups.value.reduce((total, group) => total + group.items.length, 0) + 1);
const planProgressText = computed(() =>
  preflightLoading.value
    ? t(tKey("checking"))
    : t(tKey("progress"), { done: doneCount.value, total: totalCount.value }),
);
const planReadyText = computed(() => t(tKey("task.ready"), { action: actionLabel() }));

async function acknowledge(): Promise<void> {
  if (!canAcknowledge.value) {
    return;
  }
  const seq = sessionSeq;
  running.value = true;
  error.value = null;
  stepStates.value.acknowledge = "running";
  await Promise.resolve();
  if (seq !== sessionSeq || !show.value) {
    return;
  }
  stepStates.value.acknowledge = "done";
  running.value = false;
}

function finish(seq: number): void {
  if (seq !== sessionSeq) {
    return;
  }
  error.value = null;
  stepStates.value.finalize = "done";
  running.value = false;
  finished.value = true;
  try {
    message({ kind: "success", message: successLabel() });
  } catch (e) {
    logger.error("project-lifecycle", "success feedback failed", e);
  }
  try {
    bus.dataChange.emit("project", { id: projectId.value });
  } catch (e) {
    logger.error("project-lifecycle", "project change emit failed", e);
  }
  try {
    emit("completed", props.mode);
  } catch (e) {
    logger.error("project-lifecycle", "completion event failed", e);
  }
}

async function finalize(seq: number): Promise<void> {
  if (seq !== sessionSeq) {
    return;
  }
  running.value = true;
  error.value = null;
  stepStates.value.finalize = "running";
  try {
    if (props.mode === "archive") {
      await ProjectsApi.archive({ id: projectId.value });
    } else {
      await ProjectsApi.deleteById({ id: projectId.value });
    }
  } catch (e) {
    if (seq !== sessionSeq) {
      return;
    }
    stepStates.value.finalize = "failed";
    running.value = false;
    error.value = { step: "finalize", label: actionLabel(), error: normalizeError(e) };
    return;
  }
  finish(seq);
}

async function requestFinalize(): Promise<void> {
  if (!canFinalize.value) {
    return;
  }
  if (props.mode === "delete") {
    pendingActionSeq = sessionSeq;
    showStrictConfirm.value = true;
    return;
  }
  const seq = sessionSeq;
  const confirmed = await modal({
    type: "warning",
    title: t("entity.project.action.archive.confirm.title"),
    message: t("entity.project.action.archive.confirm.message", { fullPath: fullPath.value }),
    confirmText: actionLabel(),
  });
  if (confirmed && seq === sessionSeq && show.value) {
    await finalize(seq);
  }
}

async function confirmDelete(): Promise<boolean> {
  if (props.mode !== "delete" || !canFinalize.value) {
    return false;
  }
  const seq = pendingActionSeq;
  pendingActionSeq = null;
  if (seq == null || seq !== sessionSeq || !show.value) {
    return false;
  }
  await finalize(seq);
  if (seq === sessionSeq && !error.value) {
    showStrictConfirm.value = false;
  }
  return !error.value;
}

async function retryFinalize(): Promise<void> {
  const failed = error.value;
  if (!failed || failed.step !== "finalize" || running.value) {
    return;
  }
  const seq = sessionSeq;
  if (props.mode === "delete" && failed.error.httpStatus === 404) {
    finish(seq);
    return;
  }
  if (props.mode === "archive" && failed.error.httpStatus === 409) {
    try {
      const current = await ProjectsApi.get({ id: projectId.value });
      if (seq !== sessionSeq || error.value !== failed) {
        return;
      }
      if (current.archived) {
        finish(seq);
        return;
      }
    } catch (e) {
      if (seq !== sessionSeq || error.value !== failed) {
        return;
      }
      error.value = { ...failed, error: normalizeError(e) };
      return;
    }
  }
  error.value = null;
  stepStates.value.finalize = "pending";
  await requestFinalize();
}

function onCloseGuard(done: (allow: boolean) => void): void {
  done(!running.value);
}

watch(
  show,
  shown => {
    sessionSeq += 1;
    pendingActionSeq = null;
    running.value = false;
    finished.value = false;
    error.value = null;
    showStrictConfirm.value = false;
    stepStates.value = { acknowledge: "pending", finalize: "pending" };
    if (shown && props.project) {
      void loadPreflight();
    }
  },
  { immediate: true },
);
</script>

<template>
  <LcFormDrawer
    v-model:show="show"
    :guard-close="running"
    :title="t(tKey(`title.${mode}`))"
    :width="620"
    body-content-class="libci-drawer-body libci-project-lifecycle__body"
    @close-guard="onCloseGuard"
  >
    <div class="libci-project-lifecycle">
      <p class="libci-project-lifecycle__desc">{{ t(tKey(`desc.${mode}`)) }}</p>

      <PlanList
        :done-count="doneCount"
        :final-task="planFinalTask"
        :finished="finished"
        :groups="planGroups"
        :intro-text="t(tKey('intro'))"
        :progress-text="planProgressText"
        :ready-text="stepStates.acknowledge === 'done' && !finished ? planReadyText : undefined"
        :success-text="successLabel()"
        :title="t(tKey('task.title'))"
        :total-count="totalCount"
      >
        <template #item-extra="{ item, group }">
          <span v-if="group.key === 'repos'" class="libci-project-lifecycle__meta libci-truncate">
            {{ repoData(item)?.instance?.name ?? "" }}
          </span>
          <span v-else-if="group.key === 'runners'" class="libci-project-lifecycle__meta libci-truncate">
            {{ (runnerData(item)?.tags ?? []).join(" · ") }}
          </span>
        </template>
      </PlanList>

      <div v-if="preflightFailed" class="libci-project-lifecycle__failure">
        <strong>{{ t(tKey("preflight.title")) }}</strong>
        <p>{{ t(tKey("preflight.message")) }}</p>
        <NButton :disabled="running" quaternary size="small" @click="loadPreflight">
          {{ t(tKey("preflight.retry")) }}
        </NButton>
      </div>

      <div v-if="error" class="libci-project-lifecycle__failure">
        <strong>{{ t(tKey("failure.title")) }}</strong>
        <p>{{ t(tKey("failure.message"), { step: error.label }) }}</p>
        <WidgetState :error="error.error" kind="error" />
        <NButton :disabled="running" quaternary size="small" @click="retryFinalize">
          {{ t(tKey("failure.refresh")) }}
        </NButton>
      </div>
    </div>

    <template #footer>
      <NButton :disabled="running" quaternary size="small" @click="show = false">
        {{ finished ? t(tKey("task.close")) : t("base.action.cancel.label") }}
      </NButton>
      <NButton
        v-if="stepStates.acknowledge !== 'done' && !finished"
        :disabled="!canAcknowledge"
        :loading="running"
        size="small"
        type="primary"
        @click="acknowledge"
      >
        {{ t(tKey("task.prepare")) }}
      </NButton>
      <NButton
        v-else-if="!finished"
        :disabled="!canFinalize"
        :icon="mode === 'archive' ? IconLucideArchive : IconLucideTrash2"
        :loading="running"
        size="small"
        type="primary"
        @click="requestFinalize"
      >
        {{ actionLabel() }}
      </NButton>
    </template>
  </LcFormDrawer>

  <LcStrictConfirmModal
    v-model:show="showStrictConfirm"
    :action="confirmDelete"
    :confirm-label="t('entity.project.action.delete.confirm.label')"
    :confirm-tooltip="t('entity.project.action.delete.confirm.tooltip')"
    :error="error?.error ?? null"
    :expected="fullPath"
    :field-hint="t('entity.project.action.delete.confirm.path.hint')"
    :field-label="t('base.props.fullPath')"
    :icon="IconLucideTrash2"
    :message="t('entity.project.action.delete.confirm.message', { fullPath })"
    :mismatch-message="t('feat.projectSettings.feedback.pathMismatch.title')"
    :title="t('entity.project.action.delete.confirm.title')"
    tone="danger"
  >
    <template #after-error>
      <NButton quaternary size="small" @click="retryFinalize">
        {{ t(tKey("failure.reconfirm")) }}
      </NButton>
    </template>
  </LcStrictConfirmModal>
</template>

<style scoped>
.libci-project-lifecycle {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
}

.libci-project-lifecycle__desc {
  margin: 0;
  font-size: var(--text-base);
  color: var(--libci-color-text-secondary);
}

.libci-project-lifecycle__meta {
  flex: 0 1 auto;
  min-width: 0;
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
}

.libci-project-lifecycle__failure {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  padding: var(--space-sm);
  border: 1px solid var(--libci-color-danger);
  border-radius: var(--radius-md);
  background: var(--libci-color-danger-bg);
  color: var(--libci-color-danger);
}

.libci-project-lifecycle__failure p {
  margin: 0;
  color: var(--libci-color-text-primary);
}
</style>
