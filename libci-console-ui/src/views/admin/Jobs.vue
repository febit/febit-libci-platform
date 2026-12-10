<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DataTableColumns } from "naive-ui";
import { NInput } from "naive-ui";
import type { JobAdminVO, JobAttemptStub } from "@/api/schema";
import type { DateRangeValue } from "@/shared/components/ui/DateRangePicker.vue";
import DateRangePicker from "@/shared/components/ui/DateRangePicker.vue";
import { computed, ref } from "vue";
import IconLucideFileText from "~icons/lucide/file-text";
import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import IconLucideSlidersHorizontal from "~icons/lucide/sliders-horizontal";
import IconLucideXCircle from "~icons/lucide/x-circle";
import IconTdesignReplay from "~icons/tdesign/replay";
import { AdminJobsApi } from "@/api";
import GitRepoDisplay from "@/components/git/GitRepoDisplay.vue";
import { ENUMS } from "@/components/meta/enums";
import PipelineDisplay from "@/components/pipeline/PipelineDisplay.vue";
import ProjectDisplay from "@/components/project/ProjectDisplay.vue";
import RunnerDisplay from "@/components/runner/RunnerDisplay.vue";
import StageDisplay from "@/components/stage/StageDisplay.vue";
import { isJobAttemptCancelable, isJobAttemptRetryable, isPipelineRetryable } from "@/domain/pipeline";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { useCursorTableSource } from "@/shared/table/source";
import { queryPositiveInt, queryString } from "@/shared/table/urlSync";
import AdminJobInspectionDrawer from "./components/AdminJobInspectionDrawer.vue";

const { t } = useI18n();

usePageTitle(() => t("feat.jobAdminList.title"));

const { message } = useFeedback();

const inspectedJob = ref<JobAdminVO | null>(null);
const showInspection = ref(false);

interface JobAdminUiFilter {
  q: string;
  projectId: string;
  gitRepoId: string;
  pipelineId: string;
  pipelinePlanId: string;
  jobPlanId: string;
  dateRange: DateRangeValue;
}

const PAGE_SIZE = 50;

const table = useCursorTableSource<JobAdminVO, JobAdminUiFilter>({
  rowKey: "id",
  initialSize: PAGE_SIZE,
  append: true,
  filters: {
    q: "",
    projectId: "",
    gitRepoId: "",
    pipelineId: "",
    pipelinePlanId: "",
    jobPlanId: "",
    dateRange: null,
  },
  url: {
    read: query => {
      const out: Partial<JobAdminUiFilter> = {};
      const q = queryString(query.q);
      const projectId = queryPositiveInt(query.projectId);
      const gitRepoId = queryPositiveInt(query.gitRepoId);
      const pipelineId = queryPositiveInt(query.pipelineId);
      const pipelinePlanId = queryPositiveInt(query.pipelinePlanId);
      const jobPlanId = queryPositiveInt(query.jobPlanId);
      const from = queryString(query.from);
      const to = queryString(query.to);
      if (q) {
        out.q = q;
      }
      if (projectId != null) {
        out.projectId = String(projectId);
      }
      if (gitRepoId != null) {
        out.gitRepoId = String(gitRepoId);
      }
      if (pipelineId != null) {
        out.pipelineId = String(pipelineId);
      }
      if (pipelinePlanId != null) {
        out.pipelinePlanId = String(pipelinePlanId);
      }
      if (jobPlanId != null) {
        out.jobPlanId = String(jobPlanId);
      }
      if (from && to) {
        out.dateRange = { from, to };
      }
      return out;
    },
    write: filter => ({
      q: filter.q || undefined,
      projectId: filter.projectId || undefined,
      gitRepoId: filter.gitRepoId || undefined,
      pipelineId: filter.pipelineId || undefined,
      pipelinePlanId: filter.pipelinePlanId || undefined,
      jobPlanId: filter.jobPlanId || undefined,
      from: filter.dateRange?.from,
      to: filter.dateRange?.to,
    }),
  },
  fetch: ({ after, size, filter }) =>
    AdminJobsApi.search({
      size,
      body: {
        beforeId: after != null ? Number(after) : undefined,
        q: filter.q || undefined,
        projectId: queryPositiveInt(filter.projectId),
        gitRepoId: queryPositiveInt(filter.gitRepoId),
        pipelineId: queryPositiveInt(filter.pipelineId),
        pipelinePlanId: queryPositiveInt(filter.pipelinePlanId),
        jobPlanId: queryPositiveInt(filter.jobPlanId),
        createdAfter: filter.dateRange?.from,
        createdBefore: filter.dateRange?.to,
      },
    }),
});

const cancelMutation = useMutation<{ jobId: number; attempt: number }, void>(vars => AdminJobsApi.cancel(vars), {
  onSuccess: () => {
    message({ kind: "success", message: t("entity.job.feedback.cancel.success") });
    void table.refresh();
  },
});

function handleCancel(row: JobAdminVO) {
  return async () => {
    const attempt = row.latestAttempt?.attempt;
    if (attempt == null) {
      return false;
    }
    const result = await cancelMutation.run({ jobId: row.id, attempt });
    return result.ok;
  };
}

const retryMutation = useMutation<{ jobId: number; attempt: number }, JobAttemptStub>(
  vars => AdminJobsApi.retry(vars),
  {
    onSuccess: () => {
      message({ kind: "success", message: t("entity.job.feedback.retry.success") });
      void table.refresh();
    },
  },
);

function handleRetry(row: JobAdminVO) {
  return async () => {
    const attempt = row.latestAttempt?.attempt;
    if (attempt == null) {
      return false;
    }
    return (await retryMutation.run({ jobId: row.id, attempt })).ok;
  };
}

const moreFilterFields = computed(() => [
  { key: "projectId" as const, label: t("entity.pipeline.props.projectId.label") },
  { key: "gitRepoId" as const, label: t("entity.pipeline.props.gitRepoId.label") },
  { key: "pipelineId" as const, label: t("base.props.pipelineId") },
  { key: "pipelinePlanId" as const, label: t("feat.jobAdminList.filters.pipelinePlanId.placeholder") },
  { key: "jobPlanId" as const, label: t("feat.jobAdminList.filters.jobPlanId.placeholder") },
]);
const moreFilterCount = computed(() => moreFilterFields.value.filter(f => Boolean(table.filters[f.key])).length);
const moreFiltersSummary = computed(() => {
  const selected = moreFilterFields.value
    .filter(field => Boolean(table.filters[field.key]))
    .map(field => `${field.label}: ${table.filters[field.key]}`);
  return selected.length ? selected.join(", ") : t("feat.jobAdminList.filters.more.label");
});

function renderRunner(row: JobAdminVO) {
  const runner = row.latestAttempt?.runner;
  if (runner) {
    return h(RunnerDisplay, { runner });
  }
  const runnerId = row.latestAttempt?.runnerId;
  return runnerId != null ? h(CopyableText, { value: String(runnerId), mono: true }) : "—";
}

const columns = computed<DataTableColumns<JobAdminVO>>(() => [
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
    title: t("base.props.pipeline"),
    key: "pipeline",
    minWidth: 180,
    render: row => h(PipelineDisplay, { pipeline: row.pipeline, showStatusDot: false }),
  },
  {
    title: t("base.props.pipelineId"),
    key: "pipelineId",
    width: 100,
    minWidth: 100,
    render: row => h(CopyableText, { value: String(row.pipelineId), mono: true }),
  },
  {
    title: t("entity.job.props.iid.label"),
    key: "iid",
    width: 80,
    minWidth: 80,
    render: row => h("span", { class: "libci-mono" }, `#${row.iid}`),
  },
  {
    title: t("base.props.stage"),
    key: "stage",
    width: 90,
    minWidth: 90,
    render: row => h(StageDisplay, { stage: row.jobPlan?.stage ?? null, stageIid: row.jobPlan?.stageIid ?? null }),
  },
  {
    title: t("base.props.gitRepo"),
    key: "gitRepo",
    minWidth: 200,
    render: row =>
      row.gitRepo
        ? h(GitRepoDisplay, { repo: row.gitRepo, showPath: true, link: false })
        : h(CopyableText, { value: String(row.gitRepoId), mono: true }),
  },
  {
    title: t("entity.jobAttempt.props.runner.label"),
    key: "runner",
    minWidth: 150,
    render: row => renderRunner(row),
  },
  {
    title: t("base.props.status"),
    key: "status",
    width: 100,
    minWidth: 100,
    render: row =>
      h(EnumDisplay, {
        options: ENUMS.jobAttemptStatus,
        value: row.latestAttempt?.status ?? "created",
        size: "small",
      }),
  },
  {
    title: t("base.props.name"),
    key: "name",
    minWidth: 130,
    render: row => h(CopyableText, { value: row.name ?? String(row.id) }),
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
          icon: IconLucideFileText,
          tone: "sky",
          ariaLabel: t("feat.jobAdminList.action.inspect.label"),
          tooltip: t("feat.jobAdminList.action.inspect.tooltip"),
          accessDecision: () => (row.latestAttempt?.attempt == null ? t("entity.job.status.noAttempt.label") : true),
          action: async () => {
            inspectedJob.value = row;
            showInspection.value = true;
          },
        }),
        h(ActionButton, {
          icon: IconTdesignReplay,
          tone: "teal",
          ariaLabel: t("base.action.retry.label"),
          tooltip: t("entity.job.action.retry.tooltip"),
          confirm: true,
          confirmTitle: t("entity.job.action.retry.confirm"),
          accessDecision: () => {
            const status = row.latestAttempt?.status;
            if (!status) {
              return t("entity.job.status.noAttempt.label");
            }
            if (!isJobAttemptRetryable(status)) {
              return t("entity.job.action.retry.tooltip");
            }
            const pipelineStatus = row.pipeline?.status;
            if (pipelineStatus != null && !isPipelineRetryable(pipelineStatus)) {
              return t("entity.job.action.retry.pipelineNotRetryable.tooltip");
            }
            return true;
          },
          action: handleRetry(row),
        }),
        h(ActionButton, {
          icon: IconLucideXCircle,
          tone: "danger",
          ariaLabel: t("base.action.cancel.label"),
          tooltip: t("entity.job.action.cancel.tooltip"),
          confirm: true,
          confirmTitle: t("entity.job.action.cancel.confirm"),
          accessDecision: () => {
            const status = row.latestAttempt?.status;
            if (!status) {
              return t("entity.job.status.noAttempt.label");
            }
            return isJobAttemptCancelable(status) ? true : t("entity.job.action.cancel.tooltip");
          },
          action: handleCancel(row),
        }),
      ]),
  },
]);
</script>

<template>
  <section class="libci-page admin-jobs">
    <PageHeader :desc="t('feat.jobAdminList.desc')" :title="t('feat.jobAdminList.title')">
      <template #extra>
        <ActionButton
          :action="() => table.refresh()"
          :icon="IconLucideRefreshCw"
          :tooltip="t('base.action.refresh.tooltip')"
        />
      </template>
    </PageHeader>

    <div class="libci-panel libci-panel--table">
      <LcTableToolbar :source="table" name="admin-jobs">
        <LcTableToolbarFilter name="q">
          <KeywordsSearch v-model="table.filters.q" />
        </LcTableToolbarFilter>
        <NPopover placement="bottom-start" trigger="click">
          <template #trigger>
            <NButton
              :class="{ 'libci-more-filters--active': moreFilterCount > 0 }"
              :title="moreFiltersSummary"
              class="libci-more-filters"
              quaternary
            >
              <IconLucideSlidersHorizontal class="libci-more-filters__icon" />
              <span class="libci-more-filters__label libci-truncate">{{ moreFiltersSummary }}</span>
              <span v-if="moreFilterCount > 0" class="libci-more-filters__count">{{ moreFilterCount }}</span>
            </NButton>
          </template>
          <div class="libci-stack">
            <LcTableToolbarFilter v-for="field in moreFilterFields" :key="field.key" :name="field.key">
              <NInput
                v-model:value="table.filters[field.key]"
                :placeholder="field.label"
                clearable
                style="width: 160px"
              />
            </LcTableToolbarFilter>
          </div>
        </NPopover>
        <template #actions>
          <LcTableToolbarFilter name="dateRange">
            <DateRangePicker v-model="table.filters.dateRange" />
          </LcTableToolbarFilter>
        </template>
      </LcTableToolbar>

      <LcTableView :columns="columns" :source="table">
        <template #empty>
          <span v-if="table.active.value">{{ t("entity.job.empty.noMatch") }}</span>
          <span v-else>{{ t("entity.job.empty.none") }}</span>
        </template>
      </LcTableView>
    </div>

    <AdminJobInspectionDrawer v-model:show="showInspection" :job="inspectedJob" @changed="table.reload()" />
  </section>
</template>
