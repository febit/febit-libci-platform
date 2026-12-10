<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DataTableColumns } from "naive-ui";
import type { GitRepoAdminVO } from "@/api/schema";
import type { DateRangeValue } from "@/shared/components/ui/DateRangePicker.vue";
import DateRangePicker from "@/shared/components/ui/DateRangePicker.vue";
import { computed, ref } from "vue";
import IconLucideEye from "~icons/lucide/eye";
import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import { AdminGitReposApi } from "@/api";
import GitInstanceDisplay from "@/components/git/GitInstanceDisplay.vue";
import { ENUMS } from "@/components/meta/enums";
import ProjectDisplay from "@/components/project/ProjectDisplay.vue";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { useOffsetTableSource } from "@/shared/table/source";
import { queryString } from "@/shared/table/urlSync";
import AdminGitRepoDetailDrawer from "@/views/admin/components/AdminGitRepoDetailDrawer.vue";

const { t } = useI18n();

usePageTitle(() => t("feat.gitRepoAdminList.title"));

interface GitRepoAdminUiFilter {
  q: string;
  archived: boolean | null;
  deleted: boolean | null;
  dateRange: DateRangeValue;
}

function readBool(value: Parameters<typeof queryString>[0]): boolean | undefined {
  const text = queryString(value);
  return text === "true" ? true : text === "false" ? false : undefined;
}

const table = useOffsetTableSource<GitRepoAdminVO, GitRepoAdminUiFilter>({
  rowKey: "id",
  filters: { q: "", archived: null, deleted: null, dateRange: null },
  initialSort: ["id"],
  url: {
    nav: true,
    read: query => {
      const out: Partial<GitRepoAdminUiFilter> = {};
      const q = queryString(query.q);
      const archived = readBool(query.archived);
      const deleted = readBool(query.deleted);
      const from = queryString(query.from);
      const to = queryString(query.to);
      if (q) {
        out.q = q;
      }
      if (archived !== undefined) {
        out.archived = archived;
      }
      if (deleted !== undefined) {
        out.deleted = deleted;
      }
      if (from && to) {
        out.dateRange = { from, to };
      }
      return out;
    },
    write: filter => ({
      q: filter.q || undefined,
      archived: filter.archived == null ? undefined : String(filter.archived),
      deleted: filter.deleted == null ? undefined : String(filter.deleted),
      from: filter.dateRange?.from,
      to: filter.dateRange?.to,
    }),
  },
  fetch: ({ page, filter }) =>
    AdminGitReposApi.search({
      page,
      body: {
        q: filter.q || undefined,
        archived: filter.archived ?? undefined,
        isDeleted: filter.deleted ?? undefined,
        createdAfter: filter.dateRange?.from,
        createdBefore: filter.dateRange?.to,
      },
    }),
});

const detailShow = ref(false);
const detailRepo = ref<GitRepoAdminVO | null>(null);

function openDetail(row: GitRepoAdminVO): void {
  detailRepo.value = row;
  detailShow.value = true;
}

const columns = computed<DataTableColumns<GitRepoAdminVO>>(() => [
  {
    title: t("base.props.id"),
    key: "id",
    width: 90,
    minWidth: 90,
    sorter: true,
    render: row => h(CopyableText, { value: String(row.id), mono: true }),
  },
  {
    title: t("base.props.name"),
    key: "name",
    minWidth: 160,
    sorter: true,
    render: row => h(CopyableText, { value: row.name ?? "—" }),
  },
  {
    title: t("base.props.path"),
    key: "path",
    minWidth: 200,
    sorter: true,
    render: row =>
      h(CopyableText, {
        value: row.path,
        mono: true,
        tooltip: t("entity.gitRepo.action.copyPath.label"),
      }),
  },
  {
    title: t("base.props.project"),
    key: "project",
    minWidth: 200,
    render: row => h(ProjectDisplay, { project: row.project, fallbackId: row.projectId }),
  },
  {
    title: t("base.props.instance"),
    key: "instance",
    width: 150,
    minWidth: 150,
    render: row => h(GitInstanceDisplay, { instance: row.instance, fallbackId: row.instanceId }),
  },
  {
    title: t("base.props.status"),
    key: "status",
    width: 100,
    minWidth: 100,
    render: row => {
      if (row.deletedAt != null) {
        return h(EnumDisplay, { options: ENUMS.deleted, value: true, size: "small" });
      }
      return h(EnumDisplay, { options: ENUMS.archived, value: row.archived ?? false, size: "small" });
    },
  },
  {
    title: t("base.props.createdAt"),
    key: "createdAt",
    width: 140,
    minWidth: 140,
    sorter: true,
    render: row => h(RelativeTime, { value: row.createdAt }),
  },
  {
    title: t("base.props.updatedAt"),
    key: "updatedAt",
    width: 140,
    minWidth: 140,
    sorter: true,
    render: row => h(RelativeTime, { value: row.updatedAt }),
  },
  {
    title: t("base.props.ops"),
    key: "ops",
    width: 80,
    minWidth: 80,
    fixed: "right",
    render: row =>
      h(ActionButton, {
        icon: IconLucideEye,
        ariaLabel: t("feat.gitRepoAdminList.action.view.label"),
        tooltip: t("feat.gitRepoAdminList.action.view.tooltip"),
        onClick: () => openDetail(row),
      }),
  },
]);
</script>

<template>
  <section class="libci-page admin-git-repos">
    <PageHeader :desc="t('feat.gitRepoAdminList.desc')" :title="t('feat.gitRepoAdminList.title')">
      <template #extra>
        <ActionButton
          :action="() => table.refresh()"
          :icon="IconLucideRefreshCw"
          :tooltip="t('base.action.refresh.tooltip')"
        />
      </template>
    </PageHeader>

    <div class="libci-panel libci-panel--table">
      <LcTableToolbar :source="table" name="admin-git-repos">
        <LcTableToolbarFilter name="q">
          <KeywordsSearch v-model="table.filters.q" />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="archived">
          <EnumSelect
            v-model="table.filters.archived"
            :options="ENUMS.archived"
            :placeholder="t('feat.gitRepoAdminList.filters.archived.placeholder')"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="deleted">
          <EnumSelect
            v-model="table.filters.deleted"
            :options="ENUMS.deleted"
            :placeholder="t('feat.gitRepoAdminList.filters.deleted.placeholder')"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="dateRange">
          <DateRangePicker v-model="table.filters.dateRange" />
        </LcTableToolbarFilter>
      </LcTableToolbar>

      <LcTableView :columns="columns" :source="table">
        <template #empty>
          <span v-if="table.active.value">{{ t("feat.gitRepoAdminList.empty.noMatch") }}</span>
          <span v-else>{{ t("feat.gitRepoAdminList.empty.none") }}</span>
        </template>
      </LcTableView>
    </div>

    <AdminGitRepoDetailDrawer v-model:show="detailShow" :repo="detailRepo" />
  </section>
</template>
