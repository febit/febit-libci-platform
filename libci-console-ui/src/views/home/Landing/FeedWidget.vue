<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { PipelineVO, ProjectActivityVO } from "@/api/schema";
import { NTabPane, NTabs } from "naive-ui";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import { useRouter } from "vue-router";

import { DashboardPinsApi, PipelinesApi, ProjectActivitiesApi, ProjectsApi } from "@/api";
import { useFetch } from "@/shared/composables/useFetch";
import { severityGutterStyle, verbOf } from "@/components/meta/activity";
import { ENUMS } from "@/components/meta/enums";
import { projectPipelinePath } from "@/router/projectRoutes";
import WidgetState from "@/components/ui/WidgetState.vue";
import LcInlineError from "@/shared/components/ui/LcInlineError.vue";
import { fromPromise } from "@/shared/source";

const { t } = useI18n();
const router = useRouter();

const pipelineFetch = useFetch(() => PipelinesApi.recent({ body: {} }), { immediate: true, errorsToCaller: true });
const pipelineRows = computed(() => pipelineFetch.lastData.value ?? []);
// Skeleton only when there is no data, or a stale-data reload repaints the block and the page jumps.
const pipelineLoading = computed(() => pipelineRows.value.length === 0 && pipelineFetch.loading.value);
const pipelineError = computed(() => pipelineFetch.error.value);

function openPipeline(pipeline: PipelineVO) {
  const fullPath = projectPaths.value[pipeline.projectId ?? 0];
  if (fullPath && pipeline.id != null) {
    void router.push(projectPipelinePath(fullPath, pipeline.id));
  }
}

function pipelineTitle(pipeline: PipelineVO): string {
  const parts = [`#${pipeline.iid}`];
  if (pipeline.gitRepo?.name) {
    parts.push(pipeline.gitRepo.name);
  }
  const triggeredBy = pipeline.triggeredByName || pipeline.triggeredBy;
  if (triggeredBy) {
    parts.push(triggeredBy);
  }
  return parts.join(" · ");
}

const activityNames = ref<Record<number, string>>({});
const projectPaths = ref<Record<number, string>>({});
const projectAvatarRevisions = ref<Record<number, number>>({});

interface ActivitySourceItem {
  id?: number | null;
  fullPath?: string | null;
  name?: string | null;
  avatarRevision?: number;
}

const FALLBACK_PROJECT_LIMIT = 12;
const ACTIVITY_SOURCE_LIMIT = 12;
const ACTIVITY_PER_PROJECT_LIMIT = 6;
const ACTIVITY_FEED_LIMIT = 20;

async function resolveActivitySource(): Promise<ActivitySourceItem[]> {
  let source: ActivitySourceItem[] = await DashboardPinsApi.list();
  if (!source.length) {
    const page = await ProjectsApi.search({ page: { page: 1, size: FALLBACK_PROJECT_LIMIT }, body: {} });
    source = page.rows ?? [];
  }
  const names: Record<number, string> = {};
  const paths: Record<number, string> = {};
  const versions: Record<number, number> = {};
  for (const project of source) {
    if (project.id == null) {
      continue;
    }
    if (project.fullPath) {
      paths[project.id] = project.fullPath;
    }
    names[project.id] = project.fullPath ?? project.name ?? "";
    if (project.avatarRevision != null) {
      versions[project.id] = project.avatarRevision;
    }
  }
  activityNames.value = names;
  projectPaths.value = paths;
  projectAvatarRevisions.value = versions;
  return source;
}

// Memoised so the two tabs share one project lookup; a failure clears it so the next attempt retries.
let sourcePromise: Promise<ActivitySourceItem[]> | null = null;

function projectSource(): Promise<ActivitySourceItem[]> {
  sourcePromise ??= resolveActivitySource().catch((e: unknown) => {
    sourcePromise = null;
    throw e;
  });
  return sourcePromise;
}

// Independent request: project paths drive whether the pipeline rows are clickable, so an activity failure
// (one inaccessible project rejects the whole batch) must not leave them all disabled.
const pathsFetch = useFetch(() => fromPromise(projectSource()), { immediate: true, errorsToCaller: true });

async function loadActivityRows(): Promise<ProjectActivityVO[]> {
  const source = await projectSource();
  const ids = source
    .map(project => project.id)
    .filter((id): id is number => id != null)
    .slice(0, ACTIVITY_SOURCE_LIMIT);
  if (ids.length === 0) {
    return [];
  }
  const pages = await Promise.all(
    ids.map(id =>
      ProjectActivitiesApi.search({
        projectId: id,
        size: ACTIVITY_PER_PROJECT_LIMIT,
        body: {},
      }),
    ),
  );
  const merged = pages.flatMap(page => page.rows ?? []);
  merged.sort((left, right) => (right.createdAt ?? "").localeCompare(left.createdAt ?? ""));
  return merged.slice(0, ACTIVITY_FEED_LIMIT);
}

const activityFetch = useFetch(() => fromPromise(loadActivityRows()), { immediate: true, errorsToCaller: true });
const activityRows = computed(() => activityFetch.lastData.value ?? []);
const activityLoading = computed(() => activityRows.value.length === 0 && activityFetch.loading.value);
const activityError = computed(() => activityFetch.error.value);

function actorName(activity: ProjectActivityVO): string {
  return activity.actorName ?? t("feat.home.landing.unknownActor");
}

function objectProjectName(a: ProjectActivityVO): string {
  return (a.projectId != null ? activityNames.value[a.projectId] : "") || t("feat.home.landing.unknownProject");
}

function rowTitle(a: ProjectActivityVO): string {
  const parts = [actorName(a), verbOf(a)];
  if (a.objectLabel) {
    parts.push(a.objectLabel);
  }
  parts.push(objectProjectName(a));
  return parts.join(" ");
}
</script>

<template>
  <section class="libci-panel libci-landing__feed">
    <NTabs size="small" type="line">
      <NTabPane :tab="t('feat.home.overview.recentPipelines')" name="pipelines">
        <WidgetState v-if="pipelineLoading" center kind="loading" />
        <WidgetState
          v-else-if="pipelineError"
          :error="pipelineError"
          :retry="pipelineFetch.retry"
          center
          kind="error"
        />
        <WidgetState
          v-else-if="pipelineRows.length === 0"
          :message="t('feat.home.overview.empty.noMatch')"
          kind="empty"
        />
        <div v-else class="libci-compact-list libci-compact-list--plain">
          <LcInlineError v-if="pathsFetch.error.value" :error="pathsFetch.error.value" :retry="pathsFetch.retry" />
          <!-- Rows must be real buttons: a clickable `li` is unreachable by keyboard. -->
          <NButton
            v-for="p in pipelineRows"
            :key="p.id"
            :class="{ 'libci-compact-item--clickable': !!projectPaths[p.projectId ?? 0] }"
            :disabled="!projectPaths[p.projectId ?? 0] || p.id == null"
            :title="pipelineTitle(p)"
            class="libci-compact-item libci-compact-item--tall"
            quaternary
            @click="openPipeline(p)"
          >
            <EnumDot :options="ENUMS.pipelineStatus" :value="p.status" />
            <span class="libci-feed-primary">#{{ p.iid }}</span>
            <span class="libci-feed-meta libci-truncate">{{ p.gitRepo?.name }}</span>
            <span class="libci-feed-meta libci-feed-meta--muted libci-truncate">
              <ActorTag :identity="p.triggeredBy" :name="p.triggeredByName" :size="16" />
            </span>
            <RelativeTime :live="true" :value="p.createdAt" class="libci-compact-time" />
          </NButton>
        </div>
      </NTabPane>
      <NTabPane :tab="t('feat.home.landing.tabActivity')" name="activity">
        <WidgetState v-if="activityLoading" center kind="loading" />
        <WidgetState
          v-else-if="activityError"
          :error="activityError"
          :retry="activityFetch.retry"
          center
          kind="error"
        />
        <WidgetState
          v-else-if="activityRows.length === 0"
          :message="t('feat.home.landing.emptyActivity')"
          kind="empty"
        />
        <div v-else class="libci-compact-list">
          <div
            v-for="a in activityRows"
            :key="`${a.createdAt}-${a.actorRef ?? ''}-${a.type}-${a.objectId ?? ''}`"
            :title="rowTitle(a)"
            class="libci-compact-item libci-compact-item--readonly"
          >
            <span :style="severityGutterStyle(a.severity)" aria-hidden="true" class="libci-activity-gutter" />
            <ActorTag :actor-type="a.actorType" :name="actorName(a)" :size="16" />
            <span class="libci-activity-verb">{{ verbOf(a) }}</span>
            <span class="libci-activity-object">
              <ActivityObject :row="a" icon-only />
            </span>
            <span :title="objectProjectName(a)" class="libci-activity-project">
              <AvatarView
                :id="a.projectId ?? 0"
                :name="objectProjectName(a)"
                :size="18"
                :version="projectAvatarRevisions[a.projectId ?? 0]"
                class="libci-activity-project-avatar"
                kind="project"
              />
            </span>
            <span class="libci-compact-time">
              <RelativeTime :live="true" :value="a.createdAt" />
            </span>
          </div>
        </div>
      </NTabPane>
    </NTabs>
  </section>
</template>

<style scoped>
.libci-landing__feed {
  padding: var(--space-sm);
}

/* Naive's tab pane padding must be tightened to the list rhythm. */
.libci-landing__feed :deep(.n-tab-pane) {
  padding-top: var(--space-sm);
}

.libci-feed-primary {
  flex-shrink: 0;
  font-size: var(--text-sm);
  font-weight: 600;
  color: var(--libci-color-text-primary);
}

.libci-feed-meta {
  flex: 1;
  min-width: 0;
  font-size: var(--text-sm);
  color: var(--libci-color-text-secondary);
}

/* Actor must stay shrinkable: long names must not squeeze the time column. */
.libci-feed-meta--muted {
  flex: 0 1 auto;
  min-width: 0;
  color: var(--libci-color-text-tertiary);
}

.libci-compact-item--tall {
  min-height: 20px;
}

/* Project badge must not shrink away when the row is tight. */
.libci-activity-project {
  align-items: center;
  display: inline-flex;
  flex-shrink: 0;
}

.libci-activity-project-avatar {
  border-radius: 50%;
  height: 18px;
  min-width: 18px;
  object-fit: cover;
  overflow: hidden;
  width: 18px;
}
</style>
