<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { RunnerScope, RunnerVO } from "@/api/schema";

import { useI18n } from "vue-i18n";
import { GitRepoRunnersApi, ProjectRunnersApi, SystemRunnersApi } from "@/api";
import { useFetch } from "@/shared/composables/useFetch";
import { fromPromise } from "@/shared/source";
import { requireValue } from "@/shared/utils/require";

const props = defineProps<{
  row: RunnerVO;
  scope?: RunnerScope;
  projectId?: number;
  repoId?: string;
}>();
const { t } = useI18n();

function requireProjectId(): number {
  return requireValue(props.projectId, t("entity.runner.feedback.missingProjectId.message"));
}

function requireRepoId(): string {
  return requireValue(props.repoId, t("entity.runner.feedback.missingGitRepoId.message"));
}

const detail = useFetch<RunnerVO>(
  () => {
    const id = props.row.id;
    if (id == null) {
      return fromPromise(Promise.resolve(undefined)) as unknown as ReturnType<typeof fromPromise<RunnerVO>>;
    }
    const scope = props.scope ?? "SYSTEM";
    if (scope === "PROJECT") {
      return fromPromise(ProjectRunnersApi.find({ projectId: requireProjectId(), id }));
    }
    if (scope === "GIT_REPO") {
      return fromPromise(GitRepoRunnersApi.find({ repoId: requireRepoId(), id }));
    }
    return fromPromise(SystemRunnersApi.find({ id }));
  },
  { immediate: true, errorsToCaller: true },
);

const detailVO = computed(() => detail.lastData.value ?? null);
const detailLoading = computed(() => detail.loading.value);
const detailError = computed(() => detail.error.value ?? null);

function isEmptyOrInvalid(v: unknown): boolean {
  if (v === null || v === undefined || v === "") {
    return true;
  }
  if (typeof v === "number" && Number.isNaN(v)) {
    return true;
  }
  return false;
}

function display(v: unknown): string {
  return isEmptyOrInvalid(v) ? "—" : String(v);
}

function retryFetch(): Promise<unknown> {
  return detail.run();
}
</script>

<template>
  <div class="libci-runner-detail-panel">
    <div v-if="!detailLoading && detailVO" class="libci-runner-detail">
      <DescGroup :columns="2" :title="t('entity.runner.props.group.environment.label')">
        <NDescriptionsItem :label="t('entity.runner.props.version.label')">
          {{ display(detailVO.info?.version) }}
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.runner.props.platform.label')">
          {{ `${display(detailVO.info?.platform)}/${display(detailVO.info?.architecture)}` }}
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.runner.props.executor.label')">
          {{ display(detailVO.info?.executor) }}
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.runner.props.shell.label')">
          {{ display(detailVO.info?.shell) }}
        </NDescriptionsItem>
      </DescGroup>

      <DescGroup :columns="2" :title="t('entity.runner.props.group.ownership.label')">
        <NDescriptionsItem :label="t('entity.runner.props.createdBy.label')">
          <ActorTag :identity="detailVO.createdBy" :name="detailVO.createdByName" :size="20" />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.createdAt')">
          <RelativeTime v-if="detailVO.createdAt" :value="detailVO.createdAt" live />
          <span v-else>—</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.runner.props.labels.label')" :span="2">
          {{
            display(
              Object.entries(detailVO.info?.labels ?? {})
                .map(([k, v]) => `${k}=${v}`)
                .join("；"),
            )
          }}
        </NDescriptionsItem>
      </DescGroup>

      <DescGroup :columns="2" :title="t('entity.runner.props.group.ops.label')">
        <NDescriptionsItem :label="t('base.props.description')" :span="2">
          {{ display(detailVO.description) }}
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.runner.props.maintenance.label')" :span="2">
          {{ display(detailVO.maintenanceNote) }}
        </NDescriptionsItem>
      </DescGroup>
    </div>
    <WidgetState v-else-if="detailLoading" :message="t('cmp.state.loading')" kind="loading" />
    <WidgetState v-else-if="detailError" :error="detailError" :retry="retryFetch" kind="error" />
    <WidgetState v-else :message="t('entity.runner.feedback.notFound.message')" kind="empty" />
  </div>
</template>

<style scoped>
.libci-runner-detail-panel {
  padding: var(--space-sm) var(--space-md) var(--space-md);
  max-width: 920px;
  border-top: 1px solid var(--libci-color-border);
}
</style>
