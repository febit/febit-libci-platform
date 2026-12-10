<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { missingContextError, projectNotLoadedError } from "@/shared/http/error";
import { requireValue } from "@/shared/utils/require";
import type { GitRepoForm } from "./quickLinkForm";
import { emptyGitRepoForm } from "./quickLinkForm";
import type { GitInstanceLiteVO, GitRepoBrief, GitRepoLiteVO } from "@/api/schema";
import type { GitRepoCreateUiForm } from "@/api";
import { GitInstancesApi, GitWebhooksApi, ProjectGitReposApi } from "@/api";
import type { Page } from "@/shared/contract";
import type { QuickLinkBotCredential, QuickLinkRepoView } from "./quickLinkProvider";
import { quickLinkProviderOf } from "./quickLinkProvider";
import { NAlert, NButton, NInput, NPagination, NRadio, NSpace, NStep, NSteps, NTag } from "naive-ui";
import { computed, h, reactive, ref, watch } from "vue";
import IconLucideArrowLeft from "~icons/lucide/arrow-left";
import IconLucideCheck from "~icons/lucide/check";
import IconLucideZap from "~icons/lucide/zap";
import { quickLinkKindOf } from "@/domain/git-repo";
import { useGiteaDelegateAuth, useGitLabDelegateAuth, useProjectScope } from "@/composables";
import { provideFormModel, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFetch } from "@/shared/composables/useFetch";
import { useMutation } from "@/shared/composables/useMutation";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";
import { gitRepoCreateSchema } from "@/validation";
import GitRepoFormSections from "./GitRepoFormSections.vue";

defineOptions({ name: "GitRepoQuickLinkDrawer" });

const props = defineProps<{
  gitInstanceId?: string | null;
}>();

const emit = defineEmits<{ saved: [] }>();
const show = defineModel<boolean>("show", { required: true });
const project = useProjectScope();
const { t } = useI18n();
const { message, modal } = useFeedback();

type Step = "auth" | "select" | "review" | "credential";

// NSteps numbers steps from 1.
const STEP_NUMBER: Record<Step, number> = { auth: 1, select: 2, review: 3, credential: 4 };

const step = ref<Step>("auth");
const selectedInstanceId = ref<string>(props.gitInstanceId ?? "");

const instancesFetch = useFetch<GitInstanceLiteVO[]>(() => GitInstancesApi.list({}), { immediate: true });
const providerKind = computed(() =>
  quickLinkKindOf(instancesFetch.lastData.value?.find(it => String(it.id) === selectedInstanceId.value)?.kind),
);
const provider = computed(() => quickLinkProviderOf(providerKind.value ?? "gitea"));

function authOptions() {
  return {
    projectId: () => project.brief?.id ?? null,
    gitInstanceId: () => selectedInstanceId.value,
    onGranted: () => {
      message({ kind: "success", message: t("feat.projectGitRepos.quickLink.handoff.received") });
      enterSelectStep();
    },
    onTokenDiscarded: (reason: "expired" | "scope-missing") =>
      message({
        kind: "warning",
        message: t(
          reason === "expired"
            ? "feat.projectGitRepos.quickLink.auth.expired"
            : "feat.projectGitRepos.quickLink.auth.scopeUpgraded",
        ),
      }),
    onRelayUnavailable: () => void auth.value.authorize({ inline: true }),
    onInterrupted: async (reason: "timeout" | "session-missing") => {
      if (reason === "session-missing") {
        message({ kind: "warning", message: t("feat.projectGitRepos.quickLink.handoff.noSession") });
        return;
      }
      const useInline = await modal({
        title: t("feat.projectGitRepos.quickLink.handoff.timeoutTitle"),
        message: t("feat.projectGitRepos.quickLink.handoff.timeout"),
        confirmText: t("feat.projectGitRepos.quickLink.handoff.useInline"),
        cancelText: t("base.action.cancel.label"),
        type: "warning",
      });
      if (useInline) {
        await auth.value.authorize({ inline: true });
      }
    },
  };
}

const giteaAuth = useGiteaDelegateAuth(authOptions());
const gitLabAuth = useGitLabDelegateAuth(authOptions());
const auth = computed(() => (providerKind.value === "gitlab" ? gitLabAuth : giteaAuth));

const selectedRepo = ref<QuickLinkRepoView | null>(null);
const bot = ref<QuickLinkBotCredential | null>(null);

const footerHint = computed(() => {
  if (step.value === "auth") {
    return selectedInstanceId.value ? undefined : t("feat.projectGitRepos.quickLink.auth.instanceRequired");
  }
  if (step.value === "select") {
    return selectedRepo.value
      ? t("feat.projectGitRepos.quickLink.select.selected", { name: selectedRepo.value.displayName })
      : t("feat.projectGitRepos.quickLink.select.selectHint");
  }
  return undefined;
});

function requireProjectId(): number {
  return requireValue(project.brief?.id, projectNotLoadedError());
}

function requireDelegateToken(): string {
  return requireValue(auth.value.token.value, missingContextError("quick link: missing delegate token"));
}

function requireRepo(): QuickLinkRepoView {
  return requireValue(selectedRepo.value, missingContextError("quick link: no repository selected"));
}

const botKey = ref<string | null>(null);
const collaboratorKey = ref<string | null>(null);
const createdRepoKey = ref<string | null>(null);
const createdRepoId = ref<string | null>(null);
let issueSeq = 0;

const review = useFormModel<GitRepoForm>({
  defaultValues: emptyGitRepoForm,
  schema: gitRepoCreateSchema,
});
provideFormModel(review);

const issueMutation = useMutation<void, QuickLinkBotCredential>(
  () =>
    provider.value.issue({
      projectId: requireProjectId(),
      instanceId: selectedInstanceId.value,
      repo: requireRepo(),
      token: requireDelegateToken(),
    }),
  { errorsToCaller: true },
);
const grantMutation = useMutation<void, void>(
  () =>
    provider.value.grantAccess({
      projectId: requireProjectId(),
      instanceId: selectedInstanceId.value,
      repo: requireRepo(),
      token: requireDelegateToken(),
    }),
  { errorsToCaller: true },
);
const createMutation = useMutation<GitRepoCreateUiForm, GitRepoBrief>(
  body =>
    provider.value.link({
      projectId: requireProjectId(),
      body,
      token: requireDelegateToken(),
    }),
  { errorsToCaller: true },
);

const webhookMutation = useMutation<string, void>(
  async repoId => {
    await ensureSubscription(repoId);
    await provider.value.reconcileWebhook({
      projectId: requireProjectId(),
      instanceId: selectedInstanceId.value,
      repo: requireRepo(),
      token: requireDelegateToken(),
    });
  },
  { errorsToCaller: true },
);

async function ensureSubscription(repoId: string): Promise<void> {
  const rows = await GitWebhooksApi.list({ repoId, body: {} });
  // Only an enabled webhook can fire: a disabled one silently drops every event.
  if (rows.some(row => row.enabled)) {
    return;
  }
  // Omit events so the backend applies DEFAULT_EVENTS (push + tag + MR); passing ["push"] would
  // filter out tag/MR deliveries even though the provider-side hook subscribes to all of them.
  await GitWebhooksApi.create({ repoId, body: { enabled: true } });
}

const uiError = computed(
  () =>
    issueMutation.error.value
    ?? grantMutation.error.value
    ?? createMutation.error.value
    ?? webhookMutation.error.value
    ?? auth.value.error.value
    ?? boundFetch.error.value,
);

const q = ref("");
const page = reactive({ page: 1, size: 15 });
const reposFetch = useFetch<Page<QuickLinkRepoView>>(
  ctx =>
    provider.value.search({
      gitInstanceId: selectedInstanceId.value,
      q: q.value.trim(),
      page: ctx.page,
      token: requireDelegateToken(),
    }),
  { immediate: false, errorsToCaller: true },
);

const repos = computed<QuickLinkRepoView[]>(() => reposFetch.lastData.value?.rows ?? []);
const total = computed(() => reposFetch.lastData.value?.meta.total ?? 0);

const boundFetch = useFetch<GitRepoLiteVO[]>(
  () =>
    ProjectGitReposApi.list({
      projectId: requireProjectId(),
      body: { instanceId: selectedInstanceId.value },
    }),
  { immediate: false, errorsToCaller: true },
);
const boundPaths = computed(() => new Set((boundFetch.lastData.value ?? []).map(r => r.path ?? "")));

function isLinked(repo: QuickLinkRepoView): boolean {
  // boundPaths holds the full per-instance path (GitRepoBrief.path), so compare against the provider key.
  return boundPaths.value.has(repo.key);
}

function isSelectable(repo: QuickLinkRepoView): boolean {
  return repo.canLink && !isLinked(repo);
}

function clearIssued(): void {
  bot.value = null;
  botKey.value = null;
  collaboratorKey.value = null;
  createdRepoKey.value = null;
  createdRepoId.value = null;
}

function enterSelectStep(): void {
  step.value = "select";
  clearIssued();
  selectedRepo.value = null;
  q.value = "";
  page.page = 1;
  void boundFetch.run({});
  void reposFetch.run({ page: { ...page } });
}

async function onOpened(): Promise<void> {
  ++issueSeq;
  clearIssued();
  selectedRepo.value = null;
  issueMutation.reset();
  grantMutation.reset();
  createMutation.reset();
  webhookMutation.reset();
  auth.value.reset();
  const instId = props.gitInstanceId ?? selectedInstanceId.value;
  if (!instId) {
    step.value = "auth";
    return;
  }
  // Settle the scope before restore: the provider and its token store key off the instance kind.
  selectedInstanceId.value = instId;
  if (!instancesFetch.lastData.value) {
    await instancesFetch.run();
  }
  // An unsupported kind must not fall back to the Gitea provider and issue Gitea-shaped calls.
  if (!providerKind.value) {
    message({ kind: "warning", message: t("feat.projectGitRepos.quickLink.auth.unsupportedKind") });
    show.value = false;
    return;
  }
  if (!auth.value.restore()) {
    step.value = "auth";
    return;
  }
  enterSelectStep();
}

function onClosed(): void {
  ++issueSeq;
  selectedRepo.value = null;
  clearIssued();
  // Must abandon the code on close, or the exchange completes in the background.
  auth.value.abandon();
}

watch(
  show,
  v => {
    if (v) {
      void onOpened();
    } else {
      onClosed();
    }
  },
  { immediate: true },
);

async function onStartAuth(): Promise<void> {
  if (!selectedInstanceId.value) {
    message({ kind: "warning", message: t("feat.projectGitRepos.quickLink.auth.instanceRequired") });
    return;
  }
  await auth.value.authorize();
}

function onBackToAuth(): void {
  auth.value.forget();
  step.value = "auth";
}

// Enter and the search button share this entry: guard it, or a second press queues another search.
async function searchRepos(): Promise<void> {
  if (reposFetch.loading.value) {
    return;
  }
  page.page = 1;
  await reposFetch.run({ page: { ...page } });
}

function onPageChange(p: number): void {
  page.page = p;
  void reposFetch.run({ page: { ...page } });
}

function onSelectRepo(repo: QuickLinkRepoView, checked: boolean): void {
  if (checked) {
    selectedRepo.value = repo;
  } else if (selectedRepo.value?.key === repo.key) {
    selectedRepo.value = null;
  }
}

function onNextToReview(): void {
  const repo = selectedRepo.value;
  if (!repo) {
    message({ kind: "warning", message: t("feat.projectGitRepos.quickLink.select.gitRepoRequired") });
    return;
  }
  review.reset(provider.value.toForm(repo, selectedInstanceId.value));
  step.value = "review";
}

const repoKey = computed(() => selectedRepo.value?.key ?? "");

const alreadyIssued = computed(
  () => !!bot.value && botKey.value === repoKey.value && collaboratorKey.value === repoKey.value,
);

async function onIssueBot(): Promise<boolean> {
  if (!selectedRepo.value) {
    return false;
  }
  const seq = issueSeq;
  const key = repoKey.value;
  if (botKey.value !== key) {
    const issued = await issueMutation.run();
    if (seq !== issueSeq || !show.value || !issued.ok) {
      return false;
    }
    bot.value = issued.data;
    botKey.value = key;
  }
  if (collaboratorKey.value !== key) {
    const granted = await grantMutation.run();
    if (seq !== issueSeq || !show.value || !granted.ok) {
      return false;
    }
    collaboratorKey.value = key;
  }
  step.value = "credential";
  return true;
}

// The close guard is mandatory: closing after issuing credentials but before persisting leaves orphan tokens / collaborators.
async function onCloseGuard(done: (allow: boolean) => void): Promise<void> {
  const allow = await modal({
    title: t("feat.projectGitRepos.quickLink.discard.title"),
    message: t("feat.projectGitRepos.quickLink.discard.message"),
    confirmText: t("feat.projectGitRepos.quickLink.discard.confirm"),
    cancelText: t("base.action.cancel.label"),
    type: "warning",
  });
  done(allow);
}

const cloneUrlText = computed(() => review.value.urlHttps ?? review.value.urlHttp ?? "");

async function onSubmit(): Promise<boolean> {
  const seq = issueSeq;
  const current = bot.value;
  if (!current) {
    return false;
  }
  let repoId = createdRepoKey.value === repoKey.value ? createdRepoId.value : null;
  if (!repoId) {
    const f = review.value;
    const created = await createMutation.run({
      instanceId: f.instanceId,
      name: f.name,
      path: f.path,
      urlSsh: f.urlSsh,
      urlHttp: f.urlHttp,
      urlHttps: f.urlHttps,
      cmdbUid: f.cmdbUid,
      description: f.description,
      sourceAttrs: f.sourceAttrs,
      passwordCredential: {
        username: current.username,
        password: current.token,
        issuedAt: current.issuedAt,
        expiresAt: current.expiresAt,
      },
    } satisfies GitRepoCreateUiForm);
    if (seq !== issueSeq) {
      return false;
    }
    if (!created.ok) {
      return false;
    }
    repoId = String(created.data.id);
    createdRepoKey.value = repoKey.value;
    createdRepoId.value = repoId;
  }

  const webhook = await webhookMutation.run(repoId);
  if (seq !== issueSeq) {
    return false;
  }
  if (!webhook.ok) {
    message({ kind: "warning", message: t("feat.projectGitRepos.quickLink.webhook.failed") });
    return false;
  }
  message({ kind: "success", message: t("feat.projectGitRepos.quickLink.confirm.success") });
  emit("saved");
  show.value = false;
  return true;
}
</script>

<template>
  <LcFormDrawer
    v-model:show="show"
    :error="uiError"
    :guard-close="!!bot"
    :hint="footerHint"
    :title="t('feat.projectGitRepos.quickLink.title')"
    :width="640"
    @close-guard="onCloseGuard"
  >
    <div class="libci-quick-link">
      <NSteps :current="STEP_NUMBER[step]" class="libci-quick-link__steps" status="process">
        <NStep :title="t('feat.projectGitRepos.quickLink.step.auth')" />
        <NStep :title="t('feat.projectGitRepos.quickLink.step.select')" />
        <NStep :title="t('feat.projectGitRepos.quickLink.step.review')" />
        <NStep :title="t('feat.projectGitRepos.quickLink.step.credential')" />
      </NSteps>

      <section v-if="step === 'auth'" class="libci-quick-link__body libci-quick-link__body--auth">
        <div class="libci-quick-link__pick">
          <GitInstancePickCard
            v-model="selectedInstanceId"
            :hint="t('feat.projectGitRepos.quickLink.auth.pickHint')"
            :placeholder="t('feat.projectGitRepos.quickLink.auth.instancePlaceholder')"
            :quick-link-only="true"
          />
        </div>
      </section>

      <section v-else-if="step === 'select'" class="libci-quick-link__body libci-quick-link__body--select">
        <div class="libci-quick-link__search">
          <NInput
            v-model:value="q"
            :placeholder="t('feat.projectGitRepos.quickLink.select.searchPlaceholder')"
            clearable
            @keyup.enter="searchRepos"
          />
          <NButton :aria-busy="reposFetch.loading.value || undefined" type="primary" @click="searchRepos">
            <template v-if="reposFetch.loading.value" #icon>
              <LoadingDotsFade />
            </template>
            {{ t("feat.projectGitRepos.quickLink.select.search") }}
          </NButton>
        </div>

        <p v-if="boundFetch.loading.value" class="libci-text-note">
          {{ t("feat.projectGitRepos.quickLink.select.boundChecking") }}
        </p>
        <p v-else-if="boundFetch.error.value" class="libci-text-note" role="alert">
          {{ t("feat.projectGitRepos.quickLink.select.boundFailed") }}
        </p>

        <div class="libci-quick-link__list">
          <WidgetState v-if="reposFetch.loading.value" kind="loading" />
          <WidgetState
            v-else-if="reposFetch.error.value"
            :error="reposFetch.error.value"
            :retry="searchRepos"
            kind="error"
          />
          <WidgetState
            v-else-if="repos.length === 0"
            :message="t('feat.projectGitRepos.quickLink.select.empty')"
            kind="empty"
          />
          <ul v-else class="libci-quick-link__repos">
            <li
              v-for="repo in repos"
              :key="repo.key"
              :aria-disabled="!isSelectable(repo)"
              :class="{
                'libci-quick-link__repo--disabled': !isSelectable(repo),
                'libci-quick-link__repo--selected': selectedRepo?.key === repo.key,
              }"
              class="libci-quick-link__repo"
              @click="isSelectable(repo) && onSelectRepo(repo, true)"
            >
              <NRadio
                :checked="selectedRepo?.key === repo.key"
                :disabled="!isSelectable(repo)"
                @update:checked="(c: boolean) => onSelectRepo(repo, c)"
              />
              <div class="libci-quick-link__repo-main">
                <div class="libci-quick-link__repo-name">
                  {{ repo.displayName }}
                  <ColorTag
                    v-if="repo.isPrivate"
                    :label="t('feat.projectGitRepos.quickLink.select.private')"
                    :bordered="false"
                    size="small"
                  />
                </div>
                <div class="libci-quick-link__repo-desc">
                  {{ repo.description }}
                </div>
                <NTag v-if="!repo.canLink" :bordered="false" size="small" type="warning">
                  {{ t("feat.projectGitRepos.quickLink.select.noAdmin") }}
                </NTag>
                <ColorTag
                  v-else-if="isLinked(repo)"
                  :label="t('feat.projectGitRepos.quickLink.select.alreadyImported')"
                  :bordered="false"
                  size="small"
                />
              </div>
            </li>
          </ul>
        </div>

        <NPagination
          v-if="repos.length > 0"
          :item-count="total"
          :page="page.page"
          :page-size="page.size"
          class="libci-quick-link__pager"
          @update:page="onPageChange"
        />
      </section>

      <section v-else-if="step === 'review'" class="libci-quick-link__body">
        <NAlert :bordered="false" type="info">
          {{ t("feat.projectGitRepos.quickLink.review.desc") }}
        </NAlert>
        <GitRepoFormSections mode="create" readonly>
          <template #credential>
            <p class="libci-form-hint" role="note">
              {{ t("feat.projectGitRepos.quickLink.review.credentialPending") }}
            </p>
          </template>
        </GitRepoFormSections>
      </section>

      <section v-else class="libci-quick-link__body">
        <LcFormItem :label="t('feat.projectGitRepos.quickLink.credential.cloneUrl')" display>
          <CopyableText :value="cloneUrlText" mono />
        </LcFormItem>
        <LcFormItem :label="t('feat.projectGitRepos.quickLink.credential.username')" display>
          <CopyableText :value="bot?.username" />
        </LcFormItem>
        <LcFormItem :label="t('feat.projectGitRepos.quickLink.credential.token')" display>
          <CopyableText :value="bot?.token" mono />
        </LcFormItem>
        <NAlert :bordered="false" type="warning">
          {{ t("feat.projectGitRepos.quickLink.credential.tokenOnce") }}
        </NAlert>
      </section>
    </div>

    <template #footer>
      <NSpace class="libci-quick-link__actions" justify="end">
        <NButton v-if="step === 'select'" quaternary @click="onBackToAuth">
          {{ t("feat.projectGitRepos.quickLink.action.reAuth.label") }}
        </NButton>
        <NButton
          v-else-if="step === 'review'"
          :render-icon="() => h(IconLucideArrowLeft)"
          quaternary
          @click="step = 'select'"
        >
          {{ t("feat.projectGitRepos.quickLink.action.back.label") }}
        </NButton>
        <NButton
          v-else-if="step === 'credential'"
          :render-icon="() => h(IconLucideArrowLeft)"
          quaternary
          @click="step = 'review'"
        >
          {{ t("feat.projectGitRepos.quickLink.action.back.label") }}
        </NButton>

        <!-- Not `:action`: stepping to review sends no request, and `:action` would spin then flash a check. -->
        <ActionButton
          v-if="step === 'select'"
          :disabled="!selectedRepo"
          :icon="IconLucideCheck"
          size="medium"
          tone="brand"
          @click="onNextToReview"
        >
          {{ t("feat.projectGitRepos.quickLink.select.next") }}
        </ActionButton>
        <ActionButton
          v-else-if="step === 'review'"
          :action="onIssueBot"
          :icon="IconLucideCheck"
          :inline-error="false"
          size="medium"
          tone="brand"
        >
          {{
            alreadyIssued
              ? t("feat.projectGitRepos.quickLink.review.continue")
              : t("feat.projectGitRepos.quickLink.review.confirm")
          }}
        </ActionButton>
        <ActionButton
          v-else-if="step === 'credential'"
          :action="onSubmit"
          :icon="IconLucideCheck"
          :inline-error="false"
          size="medium"
          tone="brand"
        >
          {{ t("feat.projectGitRepos.quickLink.credential.confirm") }}
        </ActionButton>
        <ActionButton
          v-else
          :action="onStartAuth"
          :disabled="!selectedInstanceId"
          :icon="IconLucideZap"
          size="medium"
          tone="brand"
        >
          {{ t("feat.projectGitRepos.quickLink.auth.start") }}
        </ActionButton>
      </NSpace>
    </template>
  </LcFormDrawer>
</template>

<style scoped>
.libci-quick-link {
  display: flex;
  flex-direction: column;
  flex: 1;
  gap: var(--space-lg);
  min-height: 0;
}

.libci-quick-link__steps {
  padding: 0 var(--space-xs);
}

.libci-quick-link__body {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
}

.libci-quick-link__body--auth,
.libci-quick-link__body--select {
  flex: 1;
  min-height: 0;
}

.libci-quick-link__actions {
  flex: none;
}

.libci-quick-link__pick {
  align-items: center;
  display: flex;
  flex: 1;
  justify-content: center;
}

.libci-quick-link__search {
  align-items: center;
  display: flex;
  flex: none;
  gap: var(--space-sm);
}

.libci-quick-link__list {
  flex: 1;
  min-height: 0;
  overflow: hidden auto;
}

.libci-quick-link__repos {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
}

.libci-quick-link__repo {
  display: flex;
  align-items: flex-start;
  gap: var(--space-sm);
  padding: var(--space-sm) var(--space-md);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-md);
  cursor: pointer;
  transition:
    background-color var(--transition-base),
    border-color var(--transition-base);
}

.libci-quick-link__repo:hover:not(.libci-quick-link__repo--disabled) {
  background: var(--libci-color-bg-hover);
}

/* Must use low-alpha primary: a hardcoded light color breaks dark-mode contrast. */
.libci-quick-link__repo--selected {
  border-color: var(--libci-color-primary-alpha-border);
  background: var(--libci-color-primary-alpha);
}

.libci-quick-link__repo--disabled {
  cursor: not-allowed;
  opacity: 0.6;
}

.libci-quick-link__repo-main {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  min-width: 0;
}

.libci-quick-link__repo-name {
  display: flex;
  align-items: center;
  gap: var(--space-6);
  font-weight: 600;
  color: var(--libci-color-text-primary);
}

.libci-quick-link__repo-desc {
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.libci-quick-link__pager {
  display: flex;
  flex: none;
  justify-content: flex-end;
}
</style>
