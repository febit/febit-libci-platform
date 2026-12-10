<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { KeysetPage, ProjectActivityVO } from "@/api/schema";
import IconLucideHistory from "~icons/lucide/history";
import { ProjectActivitiesApi } from "@/api";
import { useProjectNav, useProjectScope, useProjectScopedFetch } from "@/composables";
import { severityGutterStyle, verbOf } from "@/components/meta/activity";
import { useFetchView } from "@/shared/composables/useFetch";

defineOptions({ name: "ProjectHomeRecentActivity" });

const { t } = useI18n();
const project = useProjectScope();
const { go } = useProjectNav();

const activityFetch = useProjectScopedFetch<KeysetPage<ProjectActivityVO>>(
  projectId =>
    ProjectActivitiesApi.search({
      projectId,
      size: 8,
      body: {},
    }),
  { errorsToCaller: true },
);

const { loading, failed } = useFetchView(activityFetch);

const rows = computed(() => activityFetch.lastData.value?.rows ?? []);

function actorName(row: ProjectActivityVO): string {
  return row.actorName ?? t("entity.projectActivity.props.unknown.label");
}

function rowTitle(row: ProjectActivityVO): string {
  const parts = [actorName(row), verbOf(row)];
  if (row.objectLabel) {
    parts.push(row.objectLabel);
  }
  return parts.join(" ");
}
</script>

<template>
  <section class="libci-panel">
    <div class="libci-panel__header">
      <h3>{{ t("feat.projectHome.recentActivity") }}</h3>
      <ActionButton
        :icon="IconLucideHistory"
        :label="t('feat.projectHome.action.viewAll.label')"
        size="tiny"
        tone="info"
        @click="go('activities')"
      />
    </div>

    <WidgetState v-if="failed" :error="activityFetch.error.value" :retry="activityFetch.retry" center kind="error" />
    <WidgetState v-else-if="loading" center kind="loading" />
    <template v-else-if="rows.length > 0">
      <div class="libci-compact-list libci-compact-list--fill">
        <div
          v-for="act in rows"
          :key="`${act.createdAt}-${act.actorRef ?? ''}-${act.type}-${act.objectId ?? ''}`"
          :title="rowTitle(act)"
          class="libci-compact-item libci-compact-item--readonly"
        >
          <span :style="severityGutterStyle(act.severity)" aria-hidden="true" class="libci-activity-gutter" />
          <ActorTag :actor-type="act.actorType" :name="actorName(act)" :size="16" />
          <span class="libci-activity-verb">{{ verbOf(act) }}</span>
          <span class="libci-activity-object">
            <ActivityObject :full-path="project.brief?.fullPath" :row="act" icon-only />
          </span>
          <span class="libci-compact-time">
            <RelativeTime :live="true" :value="act.createdAt" />
          </span>
        </div>
      </div>
    </template>
    <WidgetState v-else :message="t('feat.projectActivities.empty.none')" kind="empty" />
  </section>
</template>

<style scoped>
.libci-compact-list--fill {
  flex: 1;
}
</style>
