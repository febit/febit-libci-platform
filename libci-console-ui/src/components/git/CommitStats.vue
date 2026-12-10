<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { CommitStats } from "@/api/schema";
import { computed } from "vue";

const props = defineProps<{ stats?: CommitStats | null }>();

const { t } = useI18n();

const visible = computed(() => props.stats?.additions != null || props.stats?.deletions != null);

const title = computed(() => {
  const files = props.stats?.files;
  return files == null ? undefined : t("cmp.commit.files", { n: files });
});
</script>

<template>
  <span v-if="visible" :title="title" class="libci-commit-stats">
    <Chip v-if="stats?.additions != null" size="tiny" tone="success">+{{ stats.additions }}</Chip>
    <Chip v-if="stats?.deletions != null" size="tiny" tone="danger">−{{ stats.deletions }}</Chip>
  </span>
</template>

<style scoped>
.libci-commit-stats {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
}
</style>
