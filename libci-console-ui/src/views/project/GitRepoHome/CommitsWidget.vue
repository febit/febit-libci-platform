<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitCommitLiteVO } from "@/api/schema";
import type { GitCommitRow } from "@/domain/git-commit";
import type { AccessDecision } from "@/domain/permission";
import type { AppError } from "@/shared/contract";
import IconLucidePlay from "~icons/lucide/play";
import { useThemeMode } from "@/shared/composables/useThemeMode";
import { avatarColors, avatarText } from "@/shared/utils/avatarColors";

defineOptions({ name: "GitRepoHomeCommits" });

defineProps<{
  commits: GitCommitRow[];
  loading: boolean;
  refreshing?: boolean;
  error?: AppError | null;
  canTrigger: AccessDecision;
}>();
const emit = defineEmits<{ reload: []; trigger: [commit: GitCommitLiteVO] }>();

const { t } = useI18n();
const theme = useThemeMode();

function reload(): Promise<unknown> {
  emit("reload");
  return Promise.resolve();
}
</script>

<template>
  <section :aria-busy="loading || refreshing || undefined" class="repo-home__commits">
    <WidgetState v-if="error" :error="error" :retry="reload" center kind="error" />
    <WidgetState v-else-if="loading" center kind="loading" />
    <template v-else-if="commits.length > 0">
      <div :class="{ 'libci-compact-list--refreshing': refreshing }" class="libci-compact-list">
        <div v-for="commit in commits" :key="commit.sha" class="libci-compact-row">
          <span class="libci-compact-item">
            <CommitShaDisplay :sha="commit.sha ?? null" />
            <span class="libci-compact-title libci-truncate">{{ commit.title }}</span>
            <PipelineStatusIcon :status="commit.pipelineStatus" />
            <CommitStats :stats="commit.stats" />
            <span
              v-if="commit.authorName"
              :style="avatarColors(commit.authorName, theme)"
              :title="commit.authorName"
              class="libci-compact-avatar"
              >{{ avatarText(commit.authorName) }}</span
            >
            <span class="libci-compact-time">
              <RelativeTime :live="true" :value="commit.committedAt" />
            </span>
          </span>
          <span class="libci-compact-trigger" @click.stop>
            <!-- `:action` must not be used here: it would spin and flash a success check for a panel that only opened. -->
            <ActionButton
              :access-decision="() => canTrigger"
              :icon="IconLucidePlay"
              :tooltip="t('entity.pipeline.action.trigger.label')"
              size="tiny"
              tone="teal"
              @click="emit('trigger', commit)"
            />
          </span>
        </div>
      </div>
    </template>
    <WidgetState v-else :message="t('feat.projectGitRepoHome.overview.noCommits')" kind="empty" />
  </section>
</template>

<style scoped>
.repo-home__commits {
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
  min-width: 0;
}
</style>
