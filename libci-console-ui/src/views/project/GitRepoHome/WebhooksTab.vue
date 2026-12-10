<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitRepoBrief, GitWebhook } from "@/api/schema";
import type { AccessDecision } from "@/domain/permission";
import { computed, ref } from "vue";
import IconLucidePlus from "~icons/lucide/plus";
import { GitWebhooksApi } from "@/api";
import { useFetch } from "@/shared/composables/useFetch";
import { useProjectScope } from "@/composables";
import { ProjScope } from "@/domain/project-scopes";
import GitWebhookDrawer from "@/views/project/components/GitWebhookDrawer.vue";
import GitWebhookCard from "@/views/project/components/GitWebhookCard.vue";

const props = defineProps<{
  repoId: string;
  repoName?: string;
  repo: GitRepoBrief | null;
}>();

const { t } = useI18n();
const project = useProjectScope();

const manageCode = ProjScope.GitRepoManageIntegration;
const archived = computed(() => props.repo?.archived === true);
const writeDecision = computed<AccessDecision>(() =>
  archived.value ? t("feat.projectGitRepoHome.archivedReadonly") : project.can(manageCode),
);

const integrationsFetch = useFetch<GitWebhook[]>(() => GitWebhooksApi.list({ repoId: props.repoId, body: {} }), {
  immediate: true,
  errorsToCaller: true,
});
const integrations = computed(() => integrationsFetch.lastData.value ?? []);
const integrationsError = computed(() => integrationsFetch.error.value);
const loading = computed(() => integrationsFetch.lastData.value === undefined && integrationsFetch.loading.value);

function reload(): Promise<unknown> {
  return integrationsFetch.run();
}

watch(
  () => props.repoId,
  () => void reload(),
);

const showWebhook = ref(false);
const editTarget = ref<GitWebhook | null>(null);

function openCreate() {
  editTarget.value = null;
  showWebhook.value = true;
}

function openEdit(integration: GitWebhook) {
  editTarget.value = integration;
  showWebhook.value = true;
}
</script>

<template>
  <section class="libci-page">
    <header class="libci-integrations-page__header">
      <h3>{{ t("feat.nav.integrations") }}</h3>
      <ActionButton
        v-if="integrations.length > 0"
        :access-decision="() => writeDecision"
        :icon="IconLucidePlus"
        :label="t('feat.projectIntegrations.action.add.label')"
        size="small"
        tone="brand"
        @click="openCreate"
      />
    </header>

    <div v-if="integrationsError" class="libci-integrations__state">
      <WidgetState :error="integrationsError" :retry="reload" center kind="error" />
    </div>
    <div v-else-if="loading" class="libci-integrations__state">
      <WidgetState kind="loading" />
    </div>

    <div v-else-if="integrations.length === 0" class="libci-integrations__state">
      <WidgetState :message="t('feat.projectIntegrations.empty.none')" center kind="empty" />
      <p class="libci-integrations__hint">
        {{ t("feat.projectIntegrations.empty.desc") }}
      </p>
      <ActionButton
        :access-decision="() => writeDecision"
        :icon="IconLucidePlus"
        :label="t('feat.projectIntegrations.action.create.label')"
        tone="brand"
        @click="openCreate"
      />
    </div>

    <div v-else class="libci-integrations">
      <GitWebhookCard
        v-for="w in integrations"
        :key="w.webhookId"
        :integration="w"
        :readonly="archived"
        :repo="repo"
        @changed="reload"
        @edit="openEdit(w)"
      />
    </div>

    <GitWebhookDrawer
      v-model:show="showWebhook"
      :repo-id="repoId"
      :repo-name="repoName ?? null"
      :webhook-id="editTarget?.webhookId ?? null"
      @saved="reload"
    />
  </section>
</template>

<style scoped>
.libci-integrations-page__header {
  flex: 0 0 auto;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-sm);
  padding-inline: var(--space-md);
}

.libci-integrations-page__header h3 {
  margin: 0;
  font-size: var(--text-md);
  font-weight: 600;
  color: var(--libci-color-text-primary);
}

.libci-integrations {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
  flex: 1 1 auto;
  min-height: 0;
  overflow: auto;
  padding: 0 var(--space-md) var(--space-md);
}

.libci-integrations__state {
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--space-sm);
  min-height: 0;
  padding: var(--space-md);
  text-align: center;
}

.libci-integrations__hint {
  margin: 0;
  font-size: var(--text-base);
  color: var(--libci-color-text-tertiary);
}
</style>
