<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { JobArtifactVO } from "@/api/schema";
import { NButton } from "naive-ui";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideDownload from "~icons/lucide/download";
import IconLucideFile from "~icons/lucide/file";
import IconLucidePackage from "~icons/lucide/package";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";
import { useMutation } from "@/shared/composables/useMutation";
import { formatBytes } from "@/shared/utils/size";

const props = withDefaults(
  defineProps<{
    items: JobArtifactVO[];
    download: (artifact: JobArtifactVO) => Promise<void>;
    title?: string;
    emptyText?: string;
    loading?: boolean;
  }>(),
  { title: undefined, emptyText: undefined, loading: false },
);

defineOptions({ name: "JobArtifactList" });

const { t } = useI18n();
const mutation = useMutation<JobArtifactVO, void>(artifact => props.download(artifact));
const heading = computed(() => props.title ?? t("base.props.artifacts"));

function branchFor(id: string) {
  return mutation.withTag(id);
}
</script>

<template>
  <div class="libci-job-artifact-list">
    <div class="libci-job-artifact-list__head">
      <IconLucidePackage :size="14" />
      <span class="libci-truncate">{{ heading }}</span>
      <LoadingDotsFade v-if="props.loading" :size="14" />
    </div>
    <ul v-if="props.items.length" class="libci-job-artifact-list__items">
      <li v-for="artifact in props.items" :key="artifact.id" class="libci-job-artifact-list__item">
        <IconLucideFile :size="14" class="libci-job-artifact-list__icon" />
        <span class="libci-job-artifact-list__name libci-truncate">{{ artifact.fileName ?? "—" }}</span>
        <span class="libci-job-artifact-list__size">{{ formatBytes(artifact.size) }}</span>
        <NButton
          :aria-busy="branchFor(artifact.id).loading.value || undefined"
          :aria-label="t('base.action.download.label')"
          :disabled="branchFor(artifact.id).loading.value"
          :title="t('base.action.download.label')"
          class="libci-job-artifact-list__download"
          quaternary
          size="tiny"
          @click="() => void branchFor(artifact.id).run(artifact)"
        >
          <template #icon>
            <LoadingDotsFade v-if="branchFor(artifact.id).loading.value" :size="14" />
            <IconLucideDownload v-else :size="14" />
          </template>
        </NButton>
      </li>
    </ul>
    <div v-else-if="props.emptyText" class="libci-job-artifact-list__empty">{{ props.emptyText }}</div>
  </div>
</template>

<style scoped>
.libci-job-artifact-list__head {
  align-items: center;
  display: flex;
  font-size: var(--text-base);
  font-weight: 600;
  gap: var(--space-6);
  margin-bottom: var(--space-sm);
}

.libci-job-artifact-list__items {
  display: flex;
  flex-direction: column;
  gap: var(--space-6);
}

.libci-job-artifact-list__item {
  align-items: center;
  background: var(--libci-color-bg-base);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-md);
  display: flex;
  font-size: var(--text-base);
  gap: var(--space-sm);
  padding: var(--space-sm);
}

.libci-job-artifact-list__icon {
  color: var(--libci-color-text-tertiary);
  flex-shrink: 0;
}

.libci-job-artifact-list__name {
  color: var(--libci-color-text-primary);
  flex: 1;
  min-width: 0;
}

.libci-job-artifact-list__size {
  color: var(--libci-color-text-secondary);
  flex-shrink: 0;
  font-variant-numeric: tabular-nums;
}

.libci-job-artifact-list__download {
  flex-shrink: 0;
  margin-left: var(--space-2);
}

.libci-job-artifact-list__empty {
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-base);
  padding: var(--space-section) 0;
  text-align: center;
}
</style>
