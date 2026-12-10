<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DataTableColumns } from "naive-ui";
import type { HoldoutPipelineVO } from "@/api/schema";
import { h } from "vue";
import { useRouter } from "vue-router";
import IconLucideLoader from "~icons/lucide/loader";
import { AdminOverviewApi } from "@/api";
import PipelineDisplay from "@/components/pipeline/PipelineDisplay.vue";
import Chip from "@/shared/components/ui/Chip.vue";
import { ENUMS, PIPELINE_STATUS_ICON } from "@/components/meta/enums";
import { STATUS_COLORS } from "@/shared/utils/statusColors";
import { useListTableSource } from "@/shared/table/source";

const { t } = useI18n();
const router = useRouter();

const recentSource = useListTableSource<HoldoutPipelineVO>({
  rowKey: row => row.pipelineId ?? 0,
  fetch: () => AdminOverviewApi.holdoutPipelines(),
});

const recentColumns = computed<DataTableColumns<HoldoutPipelineVO>>(() => [
  {
    title: t("base.props.pipelineId"),
    key: "pipelineId",
    width: 100,
    minWidth: 100,
    render: row => h(CopyableText, { value: String(row.pipelineId ?? "—"), mono: true }),
  },
  {
    title: t("base.props.pipeline"),
    key: "pipeline",
    minWidth: 200,
    render: row => h(PipelineDisplay, { pipeline: row.pipeline, showStatusDot: false }),
  },
  {
    title: t("base.props.status"),
    key: "status",
    width: 100,
    render: row => {
      const status = ENUMS.pipelineStatus[row.status ?? "created"];
      const icon = PIPELINE_STATUS_ICON[row.status ?? "created"] ?? IconLucideLoader;
      return h(
        Chip,
        { color: status?.color ?? STATUS_COLORS.neutral, size: "small" },
        { prefix: () => h(icon, { size: 12 }), default: () => status?.label?.() ?? row.status },
      );
    },
  },
  { title: t("base.props.stages"), key: "stageCount", width: 80, render: row => row.stageCount ?? "—" },
  {
    title: t("base.props.stage"),
    key: "currentStageIid",
    width: 80,
    render: row => (row.currentStageIid ? `#${row.currentStageIid}` : "—"),
  },
  {
    title: t("entity.pipeline.props.startedAt.label"),
    key: "startedAt",
    width: 140,
    render: row => h(RelativeTime, { value: row.startedAt }),
  },
  {
    title: t("base.props.initiatedAt"),
    key: "initiatedAt",
    width: 140,
    render: row => h(RelativeTime, { value: row.initiatedAt }),
  },
]);
</script>

<template>
  <div class="libci-panel libci-panel--flush admin-overview__card">
    <section class="libci-panel__section">
      <div class="libci-panel__section-head">
        <h3>{{ t("feat.overview.recentHoldoutPipelines") }}</h3>
        <ActionButton
          :label="t('feat.overview.action.viewAll.label')"
          size="tiny"
          tone="info"
          @click="router.push({ name: 'admin-holdouts' })"
        />
      </div>
      <div class="libci-table-scroll">
        <LcTableView :columns="recentColumns" :source="recentSource">
          <template #empty>
            {{ t("cmp.state.noPipeline") }}
          </template>
        </LcTableView>
      </div>
    </section>
  </div>
</template>

<style scoped>
/* LcTableView is flex:1; min-height:0 — it needs a definite height, max-height alone resolves to 0. */
.libci-table-scroll {
  display: flex;
  flex-direction: column;
  height: 320px;
}
</style>
