<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { missingContextError, projectNotLoadedError } from "@/shared/http/error";
import { requireValue } from "@/shared/utils/require";
import type { GiteaWebhook, GiteaWebhookTargetForm, GitRepoBrief } from "@/api/schema";
import { NAlert, NButton, NModal, NStep, NSteps } from "naive-ui";
import { computed, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import { GITEA_DELEGATE_TOKEN_HEADER, GiteaWebhooksApi } from "@/api";
import { useGiteaDelegateAuth } from "@/composables";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFetch } from "@/shared/composables/useFetch";
import { useMutation } from "@/shared/composables/useMutation";
import { ENUMS } from "@/components/meta/enums";
import { splitRepoPath } from "@/domain/git-repo";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";
import { useProjectStore } from "@/stores/project";

defineOptions({ name: "GitWebhookAutoConfigDialog" });

const props = defineProps<{
  // Gitea decides overwrite or create by matching this exact URL.
  webhookUrl: string | null;
  gitRepo: GitRepoBrief;
}>();

const show = defineModel<boolean>("show", { required: true });

const project = useProjectStore();
const { t } = useI18n();
const { message } = useFeedback();

type Status = "auth" | "querying" | "ready" | "applying" | "done";

const status = ref<Status>("auth");
const webhooks = ref<GiteaWebhook[]>([]);
let sessionSeq = 0;

const matched = computed(() => webhooks.value.find(h => h.url != null && h.url === props.webhookUrl) ?? null);

const requestBody = computed<GiteaWebhookTargetForm>(() => {
  const { owner, name } = splitRepoPath(props.gitRepo.path);
  return {
    gitInstanceId: props.gitRepo.instanceId,
    owner,
    repo: name,
  };
});

const auth = useGiteaDelegateAuth({
  projectId: () => project.projectId,
  gitInstanceId: () => String(props.gitRepo.instanceId),
  onGranted: async () => {
    message({ kind: "success", message: t("feat.projectIntegrations.autoConfig.auth.granted") });
    await inspect();
  },
  // No full-page redirect here: it would write quick-link's pending marker.
  onRelayUnavailable: reason =>
    message({
      kind: "warning",
      message: t(
        reason === "channel-unsupported"
          ? "feat.projectIntegrations.autoConfig.auth.unsupported"
          : "feat.projectIntegrations.autoConfig.auth.popupBlocked",
      ),
    }),
  onInterrupted: () => {
    status.value = "auth";
    message({ kind: "warning", message: t("feat.projectIntegrations.autoConfig.auth.timeout") });
  },
});

function requireProjectId(): number {
  return requireValue(project.projectId, projectNotLoadedError());
}

function requireDelegateToken(): string {
  return requireValue(auth.token.value, missingContextError("webhook auto-config: missing gitea delegate token"));
}

const webhooksFetch = useFetch<GiteaWebhook[]>(
  () =>
    GiteaWebhooksApi.inspect({
      projectId: requireProjectId(),
      body: requestBody.value,
      headers: { [GITEA_DELEGATE_TOKEN_HEADER]: requireDelegateToken() },
    }),
  { immediate: false, errorsToCaller: true },
);
const webhooksError = computed(() => webhooksFetch.error.value);

async function inspect(): Promise<void> {
  const seq = sessionSeq;
  status.value = "querying";
  const rows = await webhooksFetch.run();
  if (seq !== sessionSeq || !show.value) {
    return;
  }
  webhooks.value = rows ?? [];
  status.value = "ready";
}

const applyMutation = useMutation<void, void>(
  () =>
    GiteaWebhooksApi.reconcile({
      projectId: requireProjectId(),
      body: requestBody.value,
      headers: { [GITEA_DELEGATE_TOKEN_HEADER]: requireDelegateToken() },
    }),
  { errorsToCaller: true },
);

async function apply(): Promise<boolean> {
  const seq = sessionSeq;
  status.value = "applying";
  await applyMutation.run();
  if (seq !== sessionSeq || !show.value) {
    return false;
  }
  if (applyMutation.error.value) {
    status.value = "ready";
    return false;
  }
  status.value = "done";
  return true;
}

const STEP_INDEX: Record<Status, number> = {
  auth: 1,
  querying: 2,
  ready: 2,
  applying: 3,
  done: 3,
};
const currentStep = computed(() => STEP_INDEX[status.value]);
const stepsStatus = computed<"process" | "finish" | "error">(() => {
  if (status.value === "done") {
    return "finish";
  }
  const errored =
    (status.value === "auth" && auth.error.value)
    || (status.value === "ready" && webhooksError.value)
    || (status.value === "applying" && applyMutation.error.value);
  return errored ? "error" : "process";
});

async function onOpened(): Promise<void> {
  sessionSeq += 1;
  status.value = "auth";
  webhooks.value = [];
  applyMutation.reset();
  auth.reset();
  if (!auth.restore()) {
    return;
  }
  await inspect();
}

function onClosed(): void {
  sessionSeq += 1;
  // Must abandon the claim on close, or the exchange completes in the background.
  auth.abandon();
}

watch(show, v => (v ? void onOpened() : onClosed()), { immediate: true });
</script>

<template>
  <NModal
    v-model:show="show"
    :title="t('feat.projectIntegrations.autoConfig.title')"
    preset="card"
    style="width: var(--content-max)"
  >
    <div class="libci-auto-config">
      <p class="libci-auto-config__desc">
        {{ t("feat.projectIntegrations.autoConfig.desc") }}
      </p>

      <NSteps :current="currentStep" :status="stepsStatus" class="libci-auto-config__steps">
        <NStep :title="t('feat.projectIntegrations.autoConfig.step.auth')" />
        <NStep :title="t('feat.projectIntegrations.autoConfig.step.inspect')" />
        <NStep :title="t('feat.projectIntegrations.autoConfig.step.apply')" />
      </NSteps>

      <template v-if="status === 'auth'">
        <NAlert :bordered="false" :title="t('feat.projectIntegrations.autoConfig.auth.need')" type="info" />
        <WidgetState v-if="auth.error.value" :error="auth.error.value" kind="error" />
      </template>

      <WidgetState
        v-else-if="status === 'querying'"
        :message="t('feat.projectIntegrations.autoConfig.querying')"
        kind="loading"
      />

      <template v-else-if="status !== 'done'">
        <template v-if="webhooksError">
          <WidgetState :error="webhooksError" :retry="inspect" kind="error" />
        </template>

        <template v-else>
          <div class="libci-auto-config__title">
            {{ t("feat.projectIntegrations.autoConfig.query.title") }}
          </div>
          <WidgetState
            v-if="webhooks.length === 0"
            :message="t('feat.projectIntegrations.autoConfig.query.none')"
            kind="empty"
          />
          <ul v-else class="libci-compact-list libci-compact-list--plain">
            <li
              v-for="h in webhooks"
              :key="h.id ?? h.url ?? ''"
              :class="{ 'libci-auto-config__hook--target': h.id != null && h.id === matched?.id }"
              class="libci-compact-item libci-compact-item--readonly"
            >
              <span class="libci-compact-title libci-truncate">{{ h.name || `#${h.id}` }}</span>
              <code class="libci-auto-config__hook-url libci-truncate">{{ h.url || "—" }}</code>
              <span class="libci-auto-config__hook-events">{{ (h.events ?? []).join(" · ") }}</span>
              <EnumDisplay :options="ENUMS.enabled" :value="h.active ? 'true' : 'false'" size="small" />
            </li>
          </ul>

          <div class="libci-auto-config__plan">
            <div class="libci-auto-config__title">
              {{
                t(
                  matched
                    ? "feat.projectIntegrations.autoConfig.plan.update.title"
                    : "feat.projectIntegrations.autoConfig.plan.create.title",
                )
              }}
            </div>
            <p class="libci-auto-config__plan-desc">
              {{
                t(
                  matched
                    ? "feat.projectIntegrations.autoConfig.plan.update.desc"
                    : "feat.projectIntegrations.autoConfig.plan.create.desc",
                )
              }}
            </p>
            <p class="libci-auto-config__plan-target">
              {{ t("feat.projectIntegrations.autoConfig.target", { url: webhookUrl ?? "" }) }}
            </p>
          </div>
        </template>
      </template>

      <WidgetState v-if="applyMutation.error.value" :error="applyMutation.error.value" kind="error" />

      <NAlert
        v-if="status === 'done'"
        :bordered="false"
        :title="t('feat.projectIntegrations.autoConfig.done.title')"
        type="success"
      >
        {{ t("feat.projectIntegrations.autoConfig.done.desc") }}
      </NAlert>
    </div>

    <template #footer>
      <div class="libci-auto-config__actions">
        <ActionButton tone="neutral" @click="show = false">
          {{ t(status === "done" ? "base.action.close.label" : "base.action.cancel.label") }}
        </ActionButton>
        <NButton v-if="status === 'ready'" quaternary @click="inspect">
          {{ t("feat.projectIntegrations.autoConfig.action.recheck.label") }}
        </NButton>
        <NButton
          v-if="status === 'auth'"
          :aria-busy="auth.loading.value || undefined"
          type="primary"
          @click="auth.authorize()"
        >
          <template v-if="auth.loading.value" #icon>
            <LoadingDotsFade />
          </template>
          {{ t("feat.projectIntegrations.autoConfig.action.auth.label") }}
        </NButton>
        <ActionButton v-if="status === 'ready' && !webhooksError" :action="apply" tone="brand">
          {{ t("feat.projectIntegrations.autoConfig.action.apply.label") }}
        </ActionButton>
      </div>
    </template>
  </NModal>
</template>

<style scoped>
.libci-auto-config {
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
}

.libci-auto-config__steps {
  padding: 0 var(--space-xs);
}

.libci-auto-config__desc {
  margin: 0;
  font-size: var(--text-base);
  color: var(--libci-color-text-secondary);
}

.libci-auto-config__title {
  font-size: var(--text-sm);
  font-weight: 600;
  color: var(--libci-color-text-secondary);
}

.libci-auto-config__hook--target {
  background: var(--libci-color-surface-muted);
  border-left: 3px solid var(--libci-color-primary);
}

.libci-auto-config__hook-url {
  flex: 1 1 auto;
  min-width: 0;
  font-family: var(--font-mono);
  font-size: var(--text-sm);
  color: var(--libci-color-text-secondary);
}

.libci-auto-config__hook-events {
  flex: 0 0 auto;
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
}

.libci-auto-config__plan {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  padding: var(--space-sm);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-md);
  background: var(--libci-color-surface-muted);
}

.libci-auto-config__plan-desc,
.libci-auto-config__plan-target {
  margin: 0;
  font-size: var(--text-base);
  color: var(--libci-color-text-secondary);
}

.libci-auto-config__plan-target {
  font-family: var(--font-mono);
  font-size: var(--text-sm);
  color: var(--libci-color-text-primary);
  overflow-wrap: anywhere;
}

.libci-auto-config__actions {
  align-items: center;
  display: flex;
  gap: var(--space-sm);
  justify-content: flex-end;
}
</style>
