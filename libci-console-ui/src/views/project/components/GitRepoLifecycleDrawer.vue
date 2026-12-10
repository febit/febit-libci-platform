<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitRepoCardData, GitWebhook, IssuedCredentialVO, RunnerLiteVO } from "@/api/schema";
import type { AppError } from "@/shared/contract";
import { NButton } from "naive-ui";
import { computed, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideUnlink from "~icons/lucide/unlink";
import { GitRepoRunnersApi, GitReposApi, GitWebhooksApi, WebhooksApi } from "@/api";
import { useGitDelegateReauth } from "@/composables/useGitDelegateReauth";
import { GIT_REPO_QUICKLINK_REAUTH_REQUIRED, hasUsableDelegateToken } from "@/composables/useGitRepoQuickLinkCleanup";
import { quickLinkKindOfRepo } from "@/domain/git-repo";
import { useBus } from "@/shared/composables/useBus";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFetch } from "@/shared/composables/useFetch";
import { normalizeError } from "@/shared/http/error";
import { fromPromise } from "@/shared/source";
import { logger } from "@/shared/utils/logger";
import { formatExactTime } from "@/shared/utils/time";
import { ENUMS } from "@/components/meta/enums";
import EnumDisplay from "@/shared/components/enum/EnumDisplay.vue";
import type { PlanGroup, PlanItem, PlanState } from "@/components/ui/plan-list";
import PlanList from "@/components/ui/PlanList.vue";
import LcStrictConfirmModal from "@/components/ui/LcStrictConfirmModal.vue";
import LcFormDrawer from "@/shared/form/LcFormDrawer.vue";

defineOptions({ name: "GitRepoLifecycleDrawer" });

type Mode = "archive" | "unbind";
type StepKey =
  | "authorize"
  | "cleanupQuickLink"
  | "revokeCredentials"
  | "disableWebhooks"
  | "deregisterRunners"
  | "finalize";
type StepStatus = "pending" | "running" | "done" | "failed";
type Phase = "prerequisite" | "final";

interface StepDef {
  key: StepKey;
  label: string;
  run: () => Promise<void>;
}

const props = defineProps<{
  repo: GitRepoCardData;
  mode: Mode;
  beforeUnbind?: () => Promise<void>;
}>();

const emit = defineEmits<{ (e: "completed", mode: Mode): void }>();
const show = defineModel<boolean>("show", { required: true });

const { t } = useI18n();
const { message, modal } = useFeedback();
const bus = useBus();

const repoId = computed(() => String(props.repo.id));
const repoName = computed(() => props.repo.name ?? props.repo.path);

// Preflight is read-only: each widget owns its own error so one failing endpoint cannot hide the other two.
const webhooksFetch = useFetch<GitWebhook[]>(
  () => fromPromise(GitWebhooksApi.list({ repoId: repoId.value, body: {} })),
  { immediate: false, errorsToCaller: true },
);
const credentialsFetch = useFetch<IssuedCredentialVO[]>(
  () => fromPromise(GitReposApi.listActiveCredentials({ repoId: repoId.value })),
  { immediate: false, errorsToCaller: true },
);
const runnersFetch = useFetch<RunnerLiteVO[]>(
  () => fromPromise(GitRepoRunnersApi.list({ repoId: repoId.value, body: {} })),
  { immediate: false, errorsToCaller: true },
);

const webhooks = computed(() => webhooksFetch.lastData.value ?? []);
const credentials = computed(() => credentialsFetch.lastData.value ?? []);
const runners = computed(() => runnersFetch.lastData.value ?? []);
const preflightLoading = computed(
  () => webhooksFetch.loading.value || credentialsFetch.loading.value || runnersFetch.loading.value,
);
const preflightFailed = computed(() =>
  Boolean(webhooksFetch.error.value || credentialsFetch.error.value || runnersFetch.error.value),
);

async function loadPreflight(): Promise<void> {
  await Promise.all([webhooksFetch.run(), credentialsFetch.run(), runnersFetch.run()]);
}

function blankSteps(): Record<StepKey, StepStatus> {
  return {
    authorize: "pending",
    cleanupQuickLink: "pending",
    revokeCredentials: "pending",
    disableWebhooks: "pending",
    deregisterRunners: "pending",
    finalize: "pending",
  };
}

const stepStates = ref<Record<StepKey, StepStatus>>(blankSteps());
const doneItems = ref(new Set<string>());
const running = ref(false);
const finished = ref(false);
const runError = ref<{ step: StepKey; label: string; error: AppError } | null>(null);
const tokenRevision = ref(0);
const forceReauth = ref(false);
const quickLinkKind = computed(() => quickLinkKindOfRepo(props.repo));
let resolveAuthWaiter: (() => void) | null = null;
let rejectAuthWaiter: ((error: unknown) => void) | null = null;

function resetAuthWaiter(): void {
  resolveAuthWaiter = null;
  rejectAuthWaiter = null;
}

function rejectAuthWait(error: unknown): void {
  rejectAuthWaiter?.(error);
  resetAuthWaiter();
}

const { reauthorize, loading: reauthLoading } = useGitDelegateReauth({
  projectId: () => props.repo.projectId,
  gitInstanceId: () => (props.repo.instanceId == null ? null : String(props.repo.instanceId)),
  kind: () => quickLinkKind.value,
  onGranted: () => onReauthorized(),
  onInterrupted: reason => {
    const text = t(
      reason === "timeout"
        ? "feat.projectGitRepos.quickLink.handoff.timeout"
        : "feat.projectGitRepos.quickLink.handoff.noSession",
    );
    rejectAuthWait(Object.assign(new Error(text), { code: GIT_REPO_QUICKLINK_REAUTH_REQUIRED }));
    void message({ kind: "warning", message: text });
  },
});
const reauthError = computed(() => {
  const failed = runError.value;
  return (
    !!failed
    && (failed.step === "authorize" || failed.step === "cleanupQuickLink")
    && failed.error.code === GIT_REPO_QUICKLINK_REAUTH_REQUIRED
  );
});
const reauthNeeded = computed(() => {
  void tokenRevision.value;
  return props.mode === "unbind" && props.beforeUnbind != null && !hasUsableDelegateToken(props.repo);
});
const reauthRequired = computed(() => reauthError.value || reauthNeeded.value);
const showStrictConfirm = ref(false);
let sessionSeq = 0;
let pendingActionSeq: number | null = null;
let pendingPhase: Phase = "prerequisite";
// The backend exposes only the individual operations; ordering and fail-fast belong to the client.
const steps = computed<StepDef[]>(() => {
  const id = repoId.value;
  const revoke: StepDef = {
    key: "revokeCredentials",
    label: t("feat.projectGitRepos.lifecycle.step.revokeCredentials"),
    run: async () => {
      await GitReposApi.revokeCredentials({ repoId: id });
      credentials.value.forEach((credential, index) => doneItems.value.add(credentialItemId(credential, index)));
    },
  };
  const disable: StepDef = {
    key: "disableWebhooks",
    label: t("feat.projectGitRepos.lifecycle.step.disableWebhooks"),
    run: async () => {
      await Promise.all(
        webhooks.value.map(async hook => {
          await WebhooksApi.disable({ webhookId: hook.webhookId });
          doneItems.value.add(webhookItemId(hook));
        }),
      );
    },
  };
  const deregister: StepDef = {
    key: "deregisterRunners",
    label: t("feat.projectGitRepos.lifecycle.step.deregisterRunners"),
    run: async () => {
      await GitRepoRunnersApi.deregister({ repoId: id });
      runners.value.forEach((runner, index) => doneItems.value.add(runnerItemId(runner, index)));
    },
  };
  if (props.mode === "archive") {
    return [
      revoke,
      disable,
      deregister,
      {
        key: "finalize",
        label: t("feat.projectGitRepos.lifecycle.step.archive"),
        run: () => GitReposApi.archive({ repoId: id }),
      },
    ];
  }
  const cleanup: StepDef[] = props.beforeUnbind
    ? [
        {
          key: "authorize",
          label: t("feat.projectGitRepos.lifecycle.step.authorize"),
          run: async () => {
            if (!forceReauth.value && hasUsableDelegateToken(props.repo)) {
              return;
            }
            await new Promise<void>((resolve, reject) => {
              resolveAuthWaiter = resolve;
              rejectAuthWaiter = reject;
              void reauthorize().catch(rejectAuthWait);
            });
          },
        },
        {
          key: "cleanupQuickLink",
          label: t("feat.projectGitRepos.lifecycle.step.cleanupQuickLink"),
          run: async () => {
            await props.beforeUnbind?.();
            doneItems.value.add("cleanupQuickLink");
          },
        },
      ]
    : [];
  return [
    ...cleanup,
    disable,
    deregister,
    revoke,
    {
      key: "finalize",
      label: t("feat.projectGitRepos.lifecycle.step.unlink"),
      run: () => GitReposApi.unlink({ repoId: id }),
    },
  ];
});

const canPrepare = computed(
  () =>
    !running.value
    && !finished.value
    && (!runError.value || reauthError.value)
    && !preflightLoading.value
    && !preflightFailed.value,
);
const prerequisitesDone = computed(
  () =>
    !preflightLoading.value
    && !preflightFailed.value
    && steps.value
      .filter(step => step.key !== "finalize")
      .every(step =>
        step.key === "authorize" || step.key === "cleanupQuickLink"
          ? stepStates.value[step.key] === "done"
          : stepStates.value[step.key] === "done" || groupProgress(step.key).total === 0,
      ),
);
const canFinalize = computed(() => prerequisitesDone.value && !running.value && !finished.value && !runError.value);

interface CheckItem {
  key: StepKey;
  id: string;
}

function webhookItemId(hook: GitWebhook): string {
  return `webhook-${hook.webhookId}`;
}

function credentialItemId(credential: IssuedCredentialVO, index: number): string {
  return `credential-${credential.id ?? index}`;
}

function runnerItemId(runner: RunnerLiteVO, index: number): string {
  return `runner-${runner.id ?? index}`;
}

function isItemDone(item: CheckItem): boolean {
  return stepStates.value[item.key] === "done" || doneItems.value.has(item.id);
}

function itemState(key: StepKey, id: string): StepStatus {
  if (isItemDone({ key, id })) {
    return "done";
  }
  return stepStates.value[key];
}

function stepLabel(key: StepKey): string {
  return steps.value.find(step => step.key === key)?.label ?? "";
}

function groupProgress(key: StepKey): { done: number; total: number } {
  const items = checkItems.value.filter(item => item.key === key);
  return { done: items.filter(isItemDone).length, total: items.length };
}

function groupState(key: StepKey): PlanState {
  const state = stepStates.value[key];
  if (state !== "pending") {
    return state;
  }
  const { done, total } = groupProgress(key);
  if (total > 0 && done === total) {
    return "done";
  }
  return done > 0 ? "partial" : "pending";
}

const taskStateKeys = {
  webhooks: {
    pending: "feat.projectGitRepos.lifecycle.task.state.webhooks.pending",
    running: "feat.projectGitRepos.lifecycle.task.state.webhooks.running",
    done: "feat.projectGitRepos.lifecycle.task.state.webhooks.done",
    failed: "feat.projectGitRepos.lifecycle.task.state.webhooks.failed",
  },
  credentials: {
    pending: "feat.projectGitRepos.lifecycle.task.state.credentials.pending",
    running: "feat.projectGitRepos.lifecycle.task.state.credentials.running",
    done: "feat.projectGitRepos.lifecycle.task.state.credentials.done",
    failed: "feat.projectGitRepos.lifecycle.task.state.credentials.failed",
  },
  runners: {
    pending: "feat.projectGitRepos.lifecycle.task.state.runners.pending",
    running: "feat.projectGitRepos.lifecycle.task.state.runners.running",
    done: "feat.projectGitRepos.lifecycle.task.state.runners.done",
    failed: "feat.projectGitRepos.lifecycle.task.state.runners.failed",
  },
  auth: {
    pending: "feat.projectGitRepos.lifecycle.task.state.auth.pending",
    running: "feat.projectGitRepos.lifecycle.task.state.auth.running",
    done: "feat.projectGitRepos.lifecycle.task.state.auth.done",
    failed: "feat.projectGitRepos.lifecycle.task.state.auth.failed",
  },
  cleanup: {
    pending: "feat.projectGitRepos.lifecycle.task.state.cleanup.pending",
    running: "feat.projectGitRepos.lifecycle.task.state.cleanup.running",
    done: "feat.projectGitRepos.lifecycle.task.state.cleanup.done",
    failed: "feat.projectGitRepos.lifecycle.task.state.cleanup.failed",
  },
  finalArchive: {
    pending: "feat.projectGitRepos.lifecycle.task.state.finalArchive.pending",
    running: "feat.projectGitRepos.lifecycle.task.state.finalArchive.running",
    done: "feat.projectGitRepos.lifecycle.task.state.finalArchive.done",
    failed: "feat.projectGitRepos.lifecycle.task.state.finalArchive.failed",
  },
  finalUnbind: {
    pending: "feat.projectGitRepos.lifecycle.task.state.finalUnbind.pending",
    running: "feat.projectGitRepos.lifecycle.task.state.finalUnbind.running",
    done: "feat.projectGitRepos.lifecycle.task.state.finalUnbind.done",
    failed: "feat.projectGitRepos.lifecycle.task.state.finalUnbind.failed",
  },
} as const;

function taskStateLabel(group: keyof typeof taskStateKeys, state: StepStatus): string {
  return t(taskStateKeys[group][state]);
}

function finalStateLabel(state: StepStatus): string {
  return taskStateLabel(props.mode === "archive" ? "finalArchive" : "finalUnbind", state);
}

const checkItems = computed<CheckItem[]>(() => [
  ...(props.mode === "unbind" && props.beforeUnbind
    ? [
        { key: "authorize" as const, id: "authorize" },
        { key: "cleanupQuickLink" as const, id: "cleanupQuickLink" },
      ]
    : []),
  ...webhooks.value.map(hook => ({ key: "disableWebhooks" as const, id: webhookItemId(hook) })),
  ...credentials.value.map((credential, index) => ({
    key: "revokeCredentials" as const,
    id: credentialItemId(credential, index),
  })),
  ...runners.value.map((runner, index) => ({ key: "deregisterRunners" as const, id: runnerItemId(runner, index) })),
  { key: "finalize", id: "finalize" },
]);
const doneTaskCount = computed(() => checkItems.value.filter(isItemDone).length);

function createPlanItem(
  key: StepKey,
  id: string,
  label: string,
  stateGroup: keyof typeof taskStateKeys,
  data?: unknown,
): PlanItem {
  const state = itemState(key, id);
  return { id, label, state, stateLabel: taskStateLabel(stateGroup, state), data };
}

function webhookData(item: PlanItem): GitWebhook {
  return item.data as GitWebhook;
}

function credentialData(item: PlanItem): IssuedCredentialVO {
  return item.data as IssuedCredentialVO;
}

function runnerData(item: PlanItem): RunnerLiteVO {
  return item.data as RunnerLiteVO;
}

const planGroups = computed<PlanGroup[]>(() => [
  {
    key: "webhooks",
    title: t("feat.projectGitRepos.lifecycle.check.webhooks.title"),
    action: stepLabel("disableWebhooks"),
    state: groupState("disableWebhooks"),
    items: webhooks.value.map((hook, index) =>
      createPlanItem("disableWebhooks", webhookItemId(hook), hook.name || `#${index + 1}`, "webhooks", hook),
    ),
    emptyText: t("feat.projectGitRepos.lifecycle.check.webhooks.empty"),
    loading: webhooksFetch.loading.value,
    error: webhooksFetch.error.value,
    retry: webhooksFetch.retry,
  },
  {
    key: "credentials",
    title: t("feat.projectGitRepos.lifecycle.check.credentials.title"),
    action: stepLabel("revokeCredentials"),
    state: groupState("revokeCredentials"),
    items: credentials.value.map((credential, index) =>
      createPlanItem(
        "revokeCredentials",
        credentialItemId(credential, index),
        credential.name || `#${index + 1}`,
        "credentials",
        credential,
      ),
    ),
    emptyText: t("feat.projectGitRepos.lifecycle.check.credentials.empty"),
    loading: credentialsFetch.loading.value,
    error: credentialsFetch.error.value,
    retry: credentialsFetch.retry,
  },
  {
    key: "runners",
    title: t("feat.projectGitRepos.lifecycle.check.runners.title"),
    action: stepLabel("deregisterRunners"),
    state: groupState("deregisterRunners"),
    items: runners.value.map((runner, index) =>
      createPlanItem(
        "deregisterRunners",
        runnerItemId(runner, index),
        runner.name || `#${index + 1}`,
        "runners",
        runner,
      ),
    ),
    emptyText: t("feat.projectGitRepos.lifecycle.check.runners.empty"),
    loading: runnersFetch.loading.value,
    error: runnersFetch.error.value,
    retry: runnersFetch.retry,
  },
]);
const planTasks = computed<PlanItem[]>(() =>
  props.mode === "unbind" && props.beforeUnbind
    ? [
        {
          id: "authorize",
          label: stepLabel("authorize"),
          state: stepStates.value.authorize,
          stateLabel: taskStateLabel("auth", stepStates.value.authorize),
        },
        {
          id: "cleanupQuickLink",
          label: stepLabel("cleanupQuickLink"),
          state: stepStates.value.cleanupQuickLink,
          stateLabel: taskStateLabel("cleanup", stepStates.value.cleanupQuickLink),
        },
      ]
    : [],
);
const planFinalTask = computed<PlanItem>(() => ({
  id: "finalize",
  label: stepLabel("finalize"),
  state: stepStates.value.finalize,
  stateLabel: finalStateLabel(stepStates.value.finalize),
}));
const planProgressText = computed(() =>
  preflightLoading.value
    ? t("feat.projectGitRepos.lifecycle.task.checking")
    : t("feat.projectGitRepos.lifecycle.task.progress", { done: doneTaskCount.value, total: checkItems.value.length }),
);
const planIntroText = computed(() => {
  if (preflightLoading.value) {
    return t("feat.projectGitRepos.lifecycle.task.checking");
  }
  if (preflightFailed.value) {
    return t("feat.projectGitRepos.lifecycle.preflight.message");
  }
  if (reauthRequired.value) {
    return t("feat.projectGitRepos.lifecycle.reauth.message");
  }
  if (checkItems.value.length === 1) {
    return t("feat.projectGitRepos.lifecycle.task.noItems", { action: submitLabel() });
  }
  return t("feat.projectGitRepos.lifecycle.task.intro");
});
const planReadyText = computed(() => t("feat.projectGitRepos.lifecycle.task.ready", { action: submitLabel() }));
const planSuccessText = computed(() => successLabel());

function drawerTitle(): string {
  return props.mode === "archive"
    ? t("feat.projectGitRepos.lifecycle.archive.title")
    : t("feat.projectGitRepos.lifecycle.unbind.title");
}

function drawerDescription(): string {
  return props.mode === "archive"
    ? t("feat.projectGitRepos.lifecycle.archive.desc")
    : t("feat.projectGitRepos.lifecycle.unbind.desc");
}

function submitLabel(): string {
  return props.mode === "archive" ? t("base.action.archive.label") : t("entity.gitRepo.action.unbind.label");
}

function successLabel(): string {
  return props.mode === "archive"
    ? t("feat.projectGitRepos.lifecycle.archive.success")
    : t("feat.projectGitRepos.lifecycle.unbind.success");
}

function finish(seq: number): void {
  if (seq !== sessionSeq) {
    return;
  }
  running.value = false;
  finished.value = true;
  runError.value = null;
  try {
    message({ kind: "success", message: successLabel() });
  } catch (e) {
    logger.error("git-repo-lifecycle", "success feedback failed", e);
  }
  try {
    bus.dataChange.emit("project", { id: props.repo.projectId });
  } catch (e) {
    logger.error("git-repo-lifecycle", "project change emit failed", e);
  }
  try {
    emit("completed", props.mode);
  } catch (e) {
    logger.error("git-repo-lifecycle", "completion event failed", e);
  }
}

async function executePhase(phase: Phase, expectedSeq: number): Promise<void> {
  if (expectedSeq !== sessionSeq) {
    return;
  }
  const seq = sessionSeq;
  running.value = true;
  runError.value = null;
  for (const step of steps.value) {
    if (phase === "prerequisite" && step.key === "finalize") {
      continue;
    }
    if (phase === "final" && step.key !== "finalize") {
      continue;
    }
    if (seq !== sessionSeq) {
      return;
    }
    // A retry resumes from the failure: already completed steps are never applied twice.
    if (stepStates.value[step.key] === "done") {
      continue;
    }
    stepStates.value[step.key] = "running";
    try {
      await step.run();
    } catch (e) {
      if (seq !== sessionSeq) {
        return;
      }
      const normalized = normalizeError(e);
      const needsReauth = normalized.code === GIT_REPO_QUICKLINK_REAUTH_REQUIRED;
      stepStates.value[step.key] = needsReauth ? "pending" : "failed";
      if (needsReauth) {
        forceReauth.value = true;
        stepStates.value.authorize = "pending";
        stepStates.value.cleanupQuickLink = "pending";
      }
      runError.value = { step: step.key, label: step.label, error: normalized };
      running.value = false;
      return;
    }
    stepStates.value[step.key] = "done";
  }
  if (seq !== sessionSeq) {
    return;
  }
  if (phase === "final") {
    finish(seq);
    return;
  }
  running.value = false;
}

async function requestPrepare(): Promise<void> {
  if (!canPrepare.value) {
    return;
  }
  const seq = sessionSeq;
  if (props.mode === "unbind") {
    pendingActionSeq = seq;
    pendingPhase = "prerequisite";
    showStrictConfirm.value = true;
    return;
  }
  const confirmed = await modal({
    type: "warning",
    title: t("feat.projectGitRepos.lifecycle.archive.confirm.title"),
    message: t("feat.projectGitRepos.lifecycle.archive.confirm.message", { name: repoName.value }),
    confirmText: t("feat.projectGitRepos.lifecycle.task.prepare"),
  });
  if (confirmed && seq === sessionSeq && show.value) {
    await executePhase("prerequisite", seq);
  }
}

async function requestFinalize(requireConfirm = false): Promise<void> {
  if (!canFinalize.value) {
    return;
  }
  if (props.mode === "unbind") {
    pendingActionSeq = sessionSeq;
    pendingPhase = "final";
    showStrictConfirm.value = true;
    return;
  }
  if (requireConfirm) {
    const seq = sessionSeq;
    const confirmed = await modal({
      type: "warning",
      title: t("feat.projectGitRepos.lifecycle.archive.confirm.title"),
      message: t("feat.projectGitRepos.lifecycle.archive.confirm.message", { name: repoName.value }),
      confirmText: t("base.action.archive.label"),
    });
    if (!confirmed || seq !== sessionSeq) {
      return;
    }
  }
  await executePhase("final", sessionSeq);
}

async function confirmUnbind(): Promise<boolean> {
  const seq = pendingActionSeq;
  const phase = pendingPhase;
  pendingActionSeq = null;
  pendingPhase = "prerequisite";
  if (seq == null || seq !== sessionSeq || !show.value) {
    return false;
  }
  await executePhase(phase, seq);
  if (seq === sessionSeq && !runError.value) {
    showStrictConfirm.value = false;
  }
  return !runError.value;
}

function onReauthorized(): void {
  tokenRevision.value += 1;
  forceReauth.value = false;
  resolveAuthWaiter?.();
  resetAuthWaiter();
}

async function refreshAndRetry(): Promise<void> {
  const failed = runError.value;
  if (running.value || !failed) {
    return;
  }
  const seq = sessionSeq;
  if (failed.step === "finalize" && props.mode === "unbind" && failed.error.httpStatus === 404) {
    stepStates.value.finalize = "done";
    finish(seq);
    return;
  }
  if (failed.step === "finalize" && props.mode === "archive" && failed.error.httpStatus === 409) {
    try {
      const current = await GitReposApi.find({ repoId: repoId.value });
      if (seq !== sessionSeq || runError.value !== failed) {
        return;
      }
      if (current.archived === true) {
        stepStates.value.finalize = "done";
        finish(seq);
        return;
      }
    } catch (e) {
      if (seq !== sessionSeq || runError.value !== failed) {
        return;
      }
      runError.value = { ...failed, error: normalizeError(e) };
      return;
    }
  }
  const retryPhase: Phase = failed.step === "finalize" ? "final" : "prerequisite";
  if (retryPhase === "prerequisite") {
    await loadPreflight();
  }
  if (seq !== sessionSeq || runError.value !== failed || preflightFailed.value) {
    return;
  }
  stepStates.value[failed.step] = "pending";
  runError.value = null;
  if (retryPhase === "final") {
    await requestFinalize(true);
    return;
  }
  await requestPrepare();
}

function onCloseGuard(done: (allow: boolean) => void): void {
  done(!running.value);
}

watch(
  show,
  shown => {
    sessionSeq += 1;
    forceReauth.value = false;
    resetAuthWaiter();
    pendingActionSeq = null;
    pendingPhase = "prerequisite";
    running.value = false;
    finished.value = false;
    runError.value = null;
    showStrictConfirm.value = false;
    stepStates.value = blankSteps();
    doneItems.value = new Set<string>();
    if (shown) {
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
    :title="drawerTitle()"
    :width="620"
    body-content-class="libci-drawer-body libci-lifecycle__body"
    @close-guard="onCloseGuard"
  >
    <div class="libci-lifecycle">
      <p class="libci-lifecycle__desc">{{ drawerDescription() }}</p>

      <PlanList
        :done-count="doneTaskCount"
        :final-task="planFinalTask"
        :finished="finished"
        :groups="planGroups"
        :intro-text="planIntroText"
        :progress-text="planProgressText"
        :ready-text="prerequisitesDone && !finished ? planReadyText : undefined"
        :success-text="planSuccessText"
        :tasks="planTasks"
        :title="t('feat.projectGitRepos.lifecycle.task.title')"
        :total-count="checkItems.length"
      >
        <template #item-extra="{ item, group }">
          <template v-if="group.key === 'webhooks'">
            <code class="libci-lifecycle__url libci-truncate">{{ webhookData(item).url || "—" }}</code>
            <EnumDisplay
              v-if="item.state !== 'done'"
              :options="ENUMS.enabled"
              :size="'tiny'"
              :value="webhookData(item).enabled"
            />
          </template>
          <template v-else-if="group.key === 'credentials'">
            <EnumDisplay
              :options="ENUMS.issuedCredentialSubjectType"
              :size="'tiny'"
              :value="credentialData(item).subjectType"
            />
            <span class="libci-lifecycle__meta">
              {{
                credentialData(item).expiresAt
                  ? formatExactTime(credentialData(item).expiresAt)
                  : t("feat.projectGitRepos.lifecycle.props.never")
              }}
            </span>
          </template>
          <template v-else-if="group.key === 'runners'">
            <EnumDisplay
              v-if="item.state !== 'done'"
              :options="ENUMS.enabled"
              :size="'tiny'"
              :value="runnerData(item).enabled"
            />
            <EnumDisplay
              v-if="item.state !== 'done'"
              :options="ENUMS.locked"
              :size="'tiny'"
              :value="runnerData(item).locked"
            />
            <span class="libci-lifecycle__meta libci-truncate">
              {{ (runnerData(item).tags ?? []).join(" · ") || t("feat.projectGitRepos.lifecycle.props.noTags") }}
            </span>
          </template>
        </template>
      </PlanList>

      <div v-if="preflightFailed" class="libci-lifecycle__failure">
        <strong class="libci-lifecycle__failure-title">
          {{ t("feat.projectGitRepos.lifecycle.preflight.title") }}
        </strong>
        <p class="libci-lifecycle__failure-message">
          {{ t("feat.projectGitRepos.lifecycle.preflight.message") }}
        </p>
        <NButton :disabled="running" quaternary size="small" @click="loadPreflight">
          {{ t("feat.projectGitRepos.lifecycle.preflight.retry") }}
        </NButton>
      </div>

      <div v-if="runError" class="libci-lifecycle__failure">
        <strong class="libci-lifecycle__failure-title">
          {{ t("feat.projectGitRepos.lifecycle.failure.title") }}
        </strong>
        <p class="libci-lifecycle__failure-message">
          {{ t("feat.projectGitRepos.lifecycle.failure.message", { step: runError.label }) }}
        </p>
        <WidgetState :error="runError.error" kind="error" />
        <NButton :disabled="preflightLoading || running" quaternary size="small" @click="refreshAndRetry">
          {{ t("feat.projectGitRepos.lifecycle.failure.refresh") }}
        </NButton>
      </div>
    </div>

    <template #footer>
      <NButton :disabled="running" quaternary size="small" @click="show = false">
        {{ finished ? t("feat.projectGitRepos.lifecycle.task.close") : t("base.action.cancel.label") }}
      </NButton>
      <NButton
        v-if="!prerequisitesDone && !finished"
        :disabled="!canPrepare"
        :loading="running || reauthLoading"
        size="small"
        type="primary"
        @click="requestPrepare"
      >
        {{ reauthRequired ? t("base.action.reauthorize.label") : t("feat.projectGitRepos.lifecycle.task.prepare") }}
      </NButton>
      <NButton
        v-else-if="!finished"
        :disabled="!canFinalize"
        :loading="running"
        size="small"
        type="primary"
        @click="requestFinalize()"
      >
        {{ submitLabel() }}
      </NButton>
    </template>
  </LcFormDrawer>

  <LcStrictConfirmModal
    v-model:show="showStrictConfirm"
    :action="confirmUnbind"
    :confirm-label="t('feat.projectGitRepos.lifecycle.unbind.confirm.label')"
    :confirm-tooltip="t('feat.projectGitRepos.lifecycle.unbind.confirm.tooltip')"
    :error="runError?.error ?? null"
    :expected="props.repo.path"
    :field-hint="t('feat.projectGitRepos.lifecycle.unbind.confirm.pathHint')"
    :field-label="t('base.props.path')"
    :icon="IconLucideUnlink"
    :message="t('feat.projectGitRepos.unbind.confirm.message', { name: repoName })"
    :mismatch-message="t('feat.projectGitRepos.lifecycle.unbind.confirm.pathMismatch')"
    :title="t('feat.projectGitRepos.unbind.confirm.title')"
    tone="danger"
  >
    <template #after-error>
      <NButton quaternary size="small" @click="refreshAndRetry">
        {{ t("feat.projectGitRepos.lifecycle.failure.reconfirm") }}
      </NButton>
    </template>
  </LcStrictConfirmModal>
</template>

<style scoped>
.libci-lifecycle {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
}

.libci-lifecycle__desc {
  margin: 0;
  font-size: var(--text-base);
  color: var(--libci-color-text-secondary);
}

.libci-lifecycle__url {
  flex: 0 1 140px;
  min-width: 0;
  font-family: var(--font-mono);
  font-size: var(--text-sm);
  color: var(--libci-color-text-secondary);
}

.libci-lifecycle__meta {
  flex: 0 0 auto;
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
}

.libci-lifecycle__failure {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  padding: var(--space-sm);
  border: 1px solid var(--libci-color-danger);
  border-radius: var(--radius-md);
  background: var(--libci-color-danger-bg);
}

.libci-lifecycle__failure-title {
  font-size: var(--text-base);
  color: var(--libci-color-danger);
}

.libci-lifecycle__failure-message {
  margin: 0;
  font-size: var(--text-base);
  color: var(--libci-color-text-primary);
}
</style>
