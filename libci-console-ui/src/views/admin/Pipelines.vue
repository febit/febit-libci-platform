<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DataTableColumns } from "naive-ui";
import { NInput, NTooltip } from "naive-ui";
import type { PipelineAdminVO, PipelineStatus, PipelineStub } from "@/api/schema";
import type { DateRangeValue } from "@/shared/components/ui/DateRangePicker.vue";
import DateRangePicker from "@/shared/components/ui/DateRangePicker.vue";
import { computed } from "vue";
import IconLucideArrowRightLeft from "~icons/lucide/arrow-right-left";
import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import IconLucideXCircle from "~icons/lucide/x-circle";
import IconTdesignReplay from "~icons/tdesign/replay";
import { AdminPipelinesApi } from "@/api";
import ActorTag from "@/components/business/ActorTag.vue";
import GitRepoDisplay from "@/components/git/GitRepoDisplay.vue";
import { ENUMS } from "@/components/meta/enums";
import { pipelineCancelDecision, pipelineRerunDecision } from "@/components/meta/pipeline";
import ProjectDisplay from "@/components/project/ProjectDisplay.vue";
import StageSteps from "@/components/stage/StageSteps.vue";
import { isRuntimeStateMissing } from "@/domain/error-code";
import { isPipelineTerminal } from "@/domain/pipeline";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { useCursorTableSource } from "@/shared/table/source";
import { queryEnumValue, queryPositiveInt, queryString } from "@/shared/table/urlSync";

const { t } = useI18n();

usePageTitle(() => t("feat.pipelineAdminList.title"));

const { message, modal, notify } = useFeedback();

interface PipelineAdminUiFilter {
  status: PipelineStatus | null;
  projectId: string;
  gitRepoId: string;
  planId: string;
  dateRange: DateRangeValue;
}

const PAGE_SIZE = 50;

const table = useCursorTableSource<PipelineAdminVO, PipelineAdminUiFilter>({
  rowKey: "id",
  initialSize: PAGE_SIZE,
  append: true,
  filters: { status: null, projectId: "", gitRepoId: "", planId: "", dateRange: null },
  url: {
    read: query => {
      const out: Partial<PipelineAdminUiFilter> = {};
      const status = queryEnumValue(query.status, ENUMS.pipelineStatus);
      const projectId = queryPositiveInt(query.projectId);
      const gitRepoId = queryPositiveInt(query.gitRepoId);
      const planId = queryPositiveInt(query.planId);
      const from = queryString(query.from);
      const to = queryString(query.to);
      if (status) {
        out.status = status;
      }
      if (projectId != null) {
        out.projectId = String(projectId);
      }
      if (gitRepoId != null) {
        out.gitRepoId = String(gitRepoId);
      }
      if (planId != null) {
        out.planId = String(planId);
      }
      if (from && to) {
        out.dateRange = { from, to };
      }
      return out;
    },
    write: filter => ({
      status: filter.status ?? undefined,
      projectId: filter.projectId || undefined,
      gitRepoId: filter.gitRepoId || undefined,
      planId: filter.planId || undefined,
      from: filter.dateRange?.from,
      to: filter.dateRange?.to,
    }),
  },
  fetch: ({ after, size, filter }) =>
    AdminPipelinesApi.search({
      size,
      body: {
        beforeId: after != null ? Number(after) : undefined,
        status: filter.status ?? undefined,
        projectId: queryPositiveInt(filter.projectId),
        gitRepoId: queryPositiveInt(filter.gitRepoId),
        planId: queryPositiveInt(filter.planId),
        createdAfter: filter.dateRange?.from,
        createdBefore: filter.dateRange?.to,
      },
    }),
});

const advanceMutation = useMutation<PipelineAdminVO, void>(row => AdminPipelinesApi.advance({ pipelineId: row.id }), {
  onSuccess: () => {
    message({ kind: "success", message: t("feat.pipelineAdminList.feedback.advanced.message") });
    void table.refresh();
  },
});

function handleAdvance(row: PipelineAdminVO) {
  return async () => {
    const result = await advanceMutation.run(row);
    return result.ok;
  };
}

const cancelMutation = useMutation<PipelineAdminVO, void>(row => AdminPipelinesApi.cancel({ pipelineId: row.id }), {
  errorsToCaller: true,
  onSuccess: () => {
    message({ kind: "success", message: t("feat.pipelineAdminList.feedback.canceled.message") });
    void table.refresh();
  },
});

const cancelOrphanMutation = useMutation<PipelineAdminVO, void>(
  row => AdminPipelinesApi.cancelOrphan({ pipelineId: row.id }),
  {
    onSuccess: () => {
      message({ kind: "warning", message: t("feat.pipelineAdminList.feedback.forceCanceled.message") });
      void table.refresh();
    },
  },
);

function handleCancel(row: PipelineAdminVO) {
  return async () => {
    const result = await cancelMutation.run(row);
    if (result.ok) {
      return true;
    }
    if (!isRuntimeStateMissing(result.error)) {
      notify(result.error);
      return false;
    }

    const confirmed = await modal({
      title: t("entity.pipeline.action.cancelOrphan.confirm.title"),
      message: t("entity.pipeline.action.cancelOrphan.confirm.message"),
      type: "warning",
      confirmText: t("entity.pipeline.action.cancelOrphan.label"),
      dangerConfirm: true,
    });
    if (!confirmed) {
      return false;
    }
    const forced = await cancelOrphanMutation.run(row);
    return forced.ok;
  };
}

const rerunMutation = useMutation<PipelineAdminVO, PipelineStub>(
  row => AdminPipelinesApi.rerun({ pipelineId: row.id }),
  {
    onSuccess: () => {
      message({ kind: "success", message: t("feat.pipelineAdminList.feedback.rerun.message") });
      void table.refresh();
    },
  },
);

function handleRerun(row: PipelineAdminVO) {
  return async () => (await rerunMutation.run(row)).ok;
}

function renderStages(row: PipelineAdminVO) {
  const names = (row.plan?.stages ?? [])
    .map(stage => stage.name ?? stage.slug ?? (stage.iid != null ? `#${stage.iid}` : ""))
    .filter(Boolean);
  if (!names.length) {
    return h("span", { class: "libci-muted" }, "—");
  }
  return h(StageSteps, { stages: names.map(name => ({ name })) });
}

function renderStatus(row: PipelineAdminVO) {
  const status = h(EnumDisplay, { options: ENUMS.pipelineStatus, value: row.status, size: "small" });
  const reason = row.failureReason;
  if (row.status !== "failed" || !reason) {
    return status;
  }
  return h(
    NTooltip,
    { maxWidth: 360, placement: "top" },
    {
      trigger: () => status,
      default: () =>
        h("div", [
          h("div", { style: { fontWeight: "600" } }, t("entity.pipeline.props.failureReason.label")),
          h("div", { style: { overflowWrap: "anywhere", whiteSpace: "pre-wrap" } }, reason),
        ]),
    },
  );
}

const columns = computed<DataTableColumns<PipelineAdminVO>>(() => [
  {
    title: t("base.props.id"),
    key: "id",
    width: 90,
    minWidth: 90,
    render: row => h(CopyableText, { value: String(row.id), mono: true }),
  },
  {
    title: t("base.props.project"),
    key: "project",
    minWidth: 200,
    render: row => h(ProjectDisplay, { project: row.project, fallbackId: row.projectId }),
  },
  {
    title: t("entity.pipeline.props.iid.label"),
    key: "iid",
    width: 80,
    minWidth: 80,
    render: row => h("span", { class: "libci-mono" }, `#${row.iid}`),
  },
  {
    title: t("base.props.gitRepo"),
    key: "gitRepo",
    minWidth: 220,
    render: row =>
      row.gitRepo
        ? h(GitRepoDisplay, { repo: row.gitRepo, showPath: true, link: false })
        : h(CopyableText, { value: String(row.gitRepoId), mono: true }),
  },
  {
    title: t("entity.pipeline.props.triggeredBy.prefix"),
    key: "triggeredBy",
    width: 150,
    minWidth: 150,
    render: row => (row.triggeredBy ? h(ActorTag, { identity: row.triggeredBy, name: row.triggeredByName }) : "—"),
  },
  {
    title: t("entity.pipeline.props.source.label"),
    key: "source",
    width: 110,
    minWidth: 110,
    render: row =>
      row.plan?.source
        ? h(EnumDisplay, { options: ENUMS.pipelineSource, value: row.plan.source, size: "small" })
        : h("span", { class: "libci-muted" }, "—"),
  },
  {
    title: t("base.props.status"),
    key: "status",
    width: 100,
    minWidth: 100,
    render: row => renderStatus(row),
  },
  {
    title: t("base.props.stage"),
    key: "stages",
    minWidth: 180,
    render: row => renderStages(row),
  },
  {
    title: t("entity.pipeline.props.startedAt.label"),
    key: "startedAt",
    width: 140,
    minWidth: 140,
    render: row => (row.startedAt ? h(RelativeTime, { value: row.startedAt }) : "—"),
  },
  {
    title: t("base.props.createdAt"),
    key: "createdAt",
    width: 140,
    minWidth: 140,
    render: row => h(RelativeTime, { value: row.createdAt }),
  },
  {
    title: t("base.props.ops"),
    key: "ops",
    width: 130,
    minWidth: 130,
    fixed: "right",
    render: row =>
      h("div", { class: "libci-actions libci-actions--compact" }, [
        h(ActionButton, {
          icon: IconTdesignReplay,
          tone: "sky",
          ariaLabel: t("entity.pipeline.action.rerun.tooltip"),
          tooltip: t("entity.pipeline.action.rerun.tooltip"),
          confirm: true,
          confirmTitle: t("entity.pipeline.action.rerun.confirm"),
          accessDecision: () => pipelineRerunDecision(row.status, true),
          action: handleRerun(row),
        }),
        h(ActionButton, {
          icon: IconLucideArrowRightLeft,
          tone: "sky",
          ariaLabel: t("feat.pipelineAdminList.action.advance.label"),
          tooltip: t("feat.pipelineAdminList.action.advance.label"),
          confirm: true,
          confirmTitle: t("feat.pipelineAdminList.action.advance.confirm"),
          accessDecision: () =>
            isPipelineTerminal(row.status) ? t("feat.pipelineAdminList.action.advance.notNeeded.label") : true,
          action: handleAdvance(row),
        }),
        h(ActionButton, {
          icon: IconLucideXCircle,
          tone: "danger",
          ariaLabel: t("entity.pipeline.action.cancel.tooltip"),
          tooltip: t("entity.pipeline.action.cancel.tooltip"),
          confirm: true,
          confirmTitle: t("entity.pipeline.action.cancel.confirm"),
          accessDecision: () => pipelineCancelDecision(row.status, true),
          action: handleCancel(row),
        }),
      ]),
  },
]);
</script>

<template>
  <section class="libci-page admin-pipelines">
    <PageHeader :desc="t('feat.pipelineAdminList.desc')" :title="t('feat.pipelineAdminList.title')">
      <template #extra>
        <ActionButton
          :action="() => table.refresh()"
          :icon="IconLucideRefreshCw"
          :tooltip="t('base.action.refresh.tooltip')"
        />
      </template>
    </PageHeader>

    <div class="libci-panel libci-panel--table">
      <LcTableToolbar :source="table" name="admin-pipelines">
        <LcTableToolbarFilter name="status">
          <EnumSelect
            v-model="table.filters.status"
            :options="ENUMS.pipelineStatus"
            :placeholder="t('feat.pipelineAdminList.filters.status.placeholder')"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="projectId">
          <NInput
            v-model:value="table.filters.projectId"
            :placeholder="t('entity.pipeline.props.projectId.label')"
            clearable
            style="width: 130px"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="gitRepoId">
          <NInput
            v-model:value="table.filters.gitRepoId"
            :placeholder="t('entity.pipeline.props.gitRepoId.label')"
            clearable
            style="width: 130px"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="planId">
          <NInput
            v-model:value="table.filters.planId"
            :placeholder="t('entity.pipelinePlan.props.id.label')"
            clearable
            style="width: 130px"
          />
        </LcTableToolbarFilter>
        <template #actions>
          <LcTableToolbarFilter name="dateRange">
            <DateRangePicker v-model="table.filters.dateRange" />
          </LcTableToolbarFilter>
        </template>
      </LcTableToolbar>

      <LcTableView :columns="columns" :source="table">
        <template #empty>
          <span v-if="table.active.value">{{ t("cmp.state.noMatchPipeline") }}</span>
          <span v-else>{{ t("cmp.state.noPipeline") }}</span>
        </template>
      </LcTableView>
    </div>
  </section>
</template>
