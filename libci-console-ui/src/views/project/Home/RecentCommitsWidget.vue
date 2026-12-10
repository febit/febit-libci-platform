<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { PipelineVO } from "@/api/schema";
import type { CommitRun } from "@/domain/commit-runs";
import { mergeCommitRuns } from "@/domain/commit-runs";
import type { AccessDecision } from "@/domain/permission";
import { higherPermissionDecision } from "@/domain/permission";
import IconLucideEye from "~icons/lucide/eye";
import IconLucidePlay from "~icons/lucide/play";
import { PipelinesApi } from "@/api";
import { useProjectNav, useProjectScope, useProjectScopedFetch, useRealtimePipelines } from "@/composables";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFetchView } from "@/shared/composables/useFetch";
import { useThemeMode } from "@/shared/composables/useThemeMode";
import { refKindOf, refLabelOf } from "@/domain/git-ref";
import { refIconOf } from "@/components/meta/gitRef";
import { pipelineTriggeredNotice } from "@/components/meta/pipeline";
import { ProjScope } from "@/domain/project-scopes";
import { avatarColors, avatarText } from "@/shared/utils/avatarColors";
import PipelineTriggerDrawer from "../components/PipelineTriggerDrawer.vue";

defineOptions({ name: "ProjectHomeRecentCommits" });

const MAX_RECENT_COMMITS = 8;

const { t } = useI18n();
const { go, goPipeline } = useProjectNav();
const feedback = useFeedback();
const theme = useThemeMode();
const projectScope = useProjectScope();

const recentFetch = useProjectScopedFetch<PipelineVO[]>(projectId => PipelinesApi.recent({ body: { projectId } }), {
  errorsToCaller: true,
});

const { loading, failed } = useFetchView(recentFetch);

const canTrigger = computed<AccessDecision>(() =>
  projectScope.brief?.archived
    ? t("base.status.archivedReadonly")
    : higherPermissionDecision(projectScope.can(ProjScope.PipelineTrigger), t("base.action.higherPermission.tooltip")),
);

const showTrigger = ref(false);
const triggerPrefill = ref<{ gitRepoId: string; ref: string; commitSha?: string } | null>(null);

function openTriggerFor(run: CommitRun): void {
  // Older plans stored a bare commit id in `ref`: that is not a ref, and the branch it came from is
  // not recoverable from the plan, so the drawer asks for it again instead of guessing.
  const storedRef = run.ref ?? "";
  const isCommitRef = refKindOf(storedRef) === "COMMIT";
  const commitSha = run.commitSha ?? (isCommitRef ? storedRef : undefined);
  triggerPrefill.value = {
    gitRepoId: run.gitRepoId,
    ref: isCommitRef ? "" : storedRef,
    commitSha,
  };
  showTrigger.value = true;
}

function onPipelineTriggered(pipeline: PipelineVO): void {
  void recentFetch.run();
  feedback.notify(pipelineTriggeredNotice(pipeline, goPipeline));
}

const commitRuns = computed<CommitRun[]>(() =>
  mergeCommitRuns(recentFetch.lastData.value ?? []).slice(0, MAX_RECENT_COMMITS),
);

const { snapshotOf } = useRealtimePipelines(
  computed(() => commitRuns.value.map(r => r.pipelineId).filter((id): id is number => id != null)),
);

const liveCommitRuns = computed<CommitRun[]>(() =>
  commitRuns.value.map(run => {
    if (run.pipelineId == null) {
      return run;
    }
    const status = snapshotOf(run.pipelineId)?.pipeline?.status;
    return status && status !== run.status ? { ...run, status } : run;
  }),
);
</script>

<template>
  <section class="libci-panel">
    <div class="libci-panel__header">
      <h3>{{ t("feat.projectHome.recentCommits") }}</h3>
      <ActionButton
        :icon="IconLucideEye"
        :label="t('feat.projectHome.action.viewAll.label')"
        size="tiny"
        tone="info"
        @click="go('pipelines')"
      />
    </div>

    <WidgetState v-if="failed" :error="recentFetch.error.value" :retry="recentFetch.retry" center kind="error" />
    <WidgetState v-else-if="loading" center kind="loading" />
    <template v-else-if="liveCommitRuns.length > 0">
      <div class="libci-compact-list">
        <div v-for="run in liveCommitRuns" :key="run.key" class="libci-compact-row">
          <NButton
            class="libci-compact-item libci-compact-item--clickable"
            quaternary
            @click="goPipeline(run.pipelineId)"
          >
            <CommitShaDisplay :sha="run.commitSha ?? run.sha ?? null" />
            <span class="libci-compact-title libci-truncate">{{ run.title }}</span>
            <PipelineStatusIcon :status="run.status" />
            <CommitStats :stats="run.stats" />
            <Chip v-if="run.ref" :icon="refIconOf(run.ref)" :title="run.ref" size="tiny">
              {{ refLabelOf(run.ref) }}
            </Chip>
            <span
              v-if="run.count > 1"
              :title="t('feat.projectHome.runCount', { n: run.count })"
              class="libci-compact-count"
              >×{{ run.count }}</span
            >
            <span
              v-if="run.author"
              :style="avatarColors(run.author, theme)"
              :title="run.author"
              class="libci-compact-avatar"
              >{{ avatarText(run.author) }}</span
            >
            <span class="libci-compact-time">
              <RelativeTime :live="true" :value="run.time" />
            </span>
          </NButton>
          <span class="libci-compact-trigger" @click.stop>
            <!-- `:action` must not be used here: it would spin and flash a success check for a panel that only opened. -->
            <ActionButton
              :access-decision="() => canTrigger"
              :icon="IconLucidePlay"
              :tooltip="t('entity.pipeline.action.trigger.label')"
              size="tiny"
              tone="teal"
              @click="openTriggerFor(run)"
            />
          </span>
        </div>
      </div>
    </template>
    <WidgetState v-else :message="t('feat.projectHome.recentEmpty')" center kind="empty" />
  </section>

  <PipelineTriggerDrawer v-model:show="showTrigger" :prefill="triggerPrefill" @saved="onPipelineTriggered" />
</template>
