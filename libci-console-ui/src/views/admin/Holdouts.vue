<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { missingContextError } from "@/shared/http/error";
import type { DataTableColumns } from "naive-ui";
import type { HoldoutPipelineVO } from "@/api/schema";
import { computed, h } from "vue";

import IconLucideArrowRightLeft from "~icons/lucide/arrow-right-left";
import IconLucideTrash2 from "~icons/lucide/trash2";
import { AdminHoldoutPipelinesApi } from "@/api";
import { useCursorTableSource } from "@/shared/table/source";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { ENUMS } from "@/components/meta/enums";

const { t } = useI18n();

usePageTitle(() => t("feat.holdout.title"));

const { message } = useFeedback();

const PAGE_SIZE = 50;

const holdout = useCursorTableSource<HoldoutPipelineVO>({
  rowKey: "pipelineId",
  initialSize: PAGE_SIZE,
  append: true,
  fetch: ({ after, size }) => AdminHoldoutPipelinesApi.page({ after: after == null ? undefined : String(after), size }),
});

function requirePipelineId(row: HoldoutPipelineVO): number {
  if (row.pipelineId == null) {
    throw missingContextError("holdout: missing pipelineId");
  }
  return row.pipelineId;
}

const syncMutation = useMutation<HoldoutPipelineVO, void>(
  row => AdminHoldoutPipelinesApi.sync({ pipelineId: requirePipelineId(row) }),
  {
    onSuccess: () => {
      message({ kind: "success", message: t("feat.holdout.feedback.synced.title") });
      void holdout.refresh();
    },
  },
);

const removeMutation = useMutation<HoldoutPipelineVO, void>(
  row => AdminHoldoutPipelinesApi.deleteById({ pipelineId: requirePipelineId(row) }),
  {
    onSuccess: () => {
      message({ kind: "success", message: t("feat.holdout.feedback.deleted.title") });
      void holdout.refresh();
    },
  },
);

function handleSync(row: HoldoutPipelineVO) {
  return async () => {
    const result = await syncMutation.run(row);
    return result.ok;
  };
}

function handleDelete(row: HoldoutPipelineVO) {
  return async () => {
    const result = await removeMutation.run(row);
    return result.ok;
  };
}

const columns = computed<DataTableColumns<HoldoutPipelineVO>>(() => [
  {
    title: t("base.props.pipelineId"),
    key: "pipelineId",
    width: 100,
    minWidth: 100,
    render: row => h(CopyableText, { value: String(row.pipelineId), mono: true }),
  },
  {
    title: t("base.props.status"),
    key: "status",
    width: 100,
    minWidth: 100,
    render: row => h(EnumDisplay, { options: ENUMS.pipelineStatus, value: row.status, size: "small" }),
  },
  {
    title: t("base.props.stage"),
    key: "stage",
    width: 90,
    minWidth: 90,
    render: row => (row.currentStageIid == null ? "—" : `${row.currentStageIid}/${row.stageCount ?? "?"}`),
  },
  {
    title: t("base.props.pipeline"),
    key: "pipeline",
    minWidth: 240,
    render: row => h(PipelineDisplay, { pipeline: row.pipeline, showStatusDot: false }),
  },
  {
    title: t("base.props.initiatedAt"),
    key: "initiatedAt",
    width: 140,
    minWidth: 140,
    render: row => h(RelativeTime, { value: row.initiatedAt }),
  },
  {
    title: t("base.props.completedAt"),
    key: "completedAt",
    width: 140,
    minWidth: 140,
    render: row => (row.completedAt ? h(RelativeTime, { value: row.completedAt }) : "—"),
  },
  {
    title: t("base.props.revision"),
    key: "revision",
    width: 100,
    minWidth: 100,
    render: row => h("span", { class: "libci-mono" }, row.revision ?? "—"),
  },
  {
    title: t("base.props.ops"),
    key: "ops",
    width: 120,
    minWidth: 120,
    fixed: "right",
    render: row =>
      h("div", { class: "libci-actions libci-actions--compact" }, [
        h(ActionButton, {
          icon: IconLucideArrowRightLeft,
          tone: "sky",
          ariaLabel: t("feat.holdout.action.sync.label"),
          tooltip: t("feat.holdout.action.sync.label"),
          confirm: true,
          confirmTitle: t("feat.holdout.action.sync.confirm"),
          action: handleSync(row),
        }),
        h(ActionButton, {
          icon: IconLucideTrash2,
          tone: "danger",
          ariaLabel: t("base.action.delete.label"),
          tooltip: t("base.action.delete.label"),
          confirm: true,
          confirmTitle: t("feat.holdout.action.delete.confirm", { pipelineId: row.pipelineId }),
          action: handleDelete(row),
        }),
      ]),
  },
]);
</script>

<template>
  <section class="libci-page admin-holdout">
    <PageHeader :desc="t('feat.holdout.desc')" :title="t('feat.holdout.title')" />

    <div class="libci-panel libci-panel--table">
      <LcTableToolbar :clearable="false" :source="holdout" />
      <LcTableView :columns="columns" :source="holdout">
        <template #empty>
          {{ t("feat.holdout.empty.none") }}
        </template>
      </LcTableView>
    </div>
  </section>
</template>
