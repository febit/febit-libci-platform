<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DataTableColumns } from "naive-ui";
import { NButton } from "naive-ui";
import type { ProjectAdminFilter, ProjectVO, Visibility } from "@/api/schema";
import type { ActionHandler, AppError } from "@/shared/contract";
import IconLucideArchive from "~icons/lucide/archive";
import IconLucideArchiveRestore from "~icons/lucide/archive-restore";
import IconLucidePencil from "~icons/lucide/pencil";
import IconLucidePlus from "~icons/lucide/plus";
import IconLucideTrash2 from "~icons/lucide/trash2";
import IconLucideUsers from "~icons/lucide/users";

import { AdminProjectsApi } from "@/api";
import { AdminScope } from "@/domain/admin-scopes";
import LcStrictConfirmModal from "@/components/ui/LcStrictConfirmModal.vue";
import { useCreateWizard, useProjectArchiveConfirm } from "@/composables";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { useOffsetTableSource } from "@/shared/table/source";
import { queryEnumList, queryPositiveInt, queryString } from "@/shared/table/urlSync";
import { useBus } from "@/shared/composables/useBus";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { ENUMS } from "@/components/meta/enums";
import EnumDisplay from "@/shared/components/enum/EnumDisplay.vue";
import { renderEnumDisplay } from "@/shared/components/enum/renderEnumDisplay";
import { renderAvatar } from "@/components/business/renderAvatar";
import AdminProjectMembersDrawer from "@/views/admin/components/AdminProjectMembersDrawer.vue";
import AdminProjectSettingsDrawer from "@/views/admin/components/AdminProjectSettingsDrawer.vue";

const { t } = useI18n();

usePageTitle(() => t("feat.projectList.title"));

const { message } = useFeedback();
const { dataChange } = useBus();
const confirmArchive = useProjectArchiveConfirm();

const { open: openCreateWizard } = useCreateWizard();

function openCreateProject() {
  openCreateWizard({ target: "project", mode: "admin" });
}

function spacePathOf(row: ProjectVO): string {
  const idx = row.fullPath.lastIndexOf("/");
  return idx > 0 ? row.fullPath.slice(0, idx) : "";
}

function rootSpacePathOf(row: ProjectVO): string {
  return spacePathOf(row).split("/")[0] || "";
}

type ProjectListFilter = Omit<ProjectAdminFilter, "spaceId"> & { spaceId?: number | null };
const projectTable = useOffsetTableSource<ProjectVO, ProjectListFilter>({
  rowKey: "id",
  filters: { q: "", visibilities: [], spaceId: undefined },
  initialSize: 20,
  initialSort: ["updatedAt"],
  initialOrder: "desc",
  url: {
    nav: true,
    read: query => {
      const out: Partial<ProjectListFilter> = {};
      const q = queryString(query.q);
      const spaceId = queryPositiveInt(query.spaceId);
      const visibilities = queryEnumList<Visibility>(query.visibilities, ENUMS.visibility);
      if (q) {
        out.q = q;
      }
      if (spaceId != null) {
        out.spaceId = spaceId;
      }
      if (visibilities) {
        out.visibilities = visibilities;
      }
      return out;
    },
    write: filter => ({
      q: filter.q || undefined,
      spaceId: filter.spaceId == null ? undefined : String(filter.spaceId),
      visibilities: filter.visibilities?.length ? filter.visibilities.join(",") : undefined,
    }),
  },
  fetch: ({ page, filter }) =>
    AdminProjectsApi.search({ page, body: { ...filter, spaceId: filter.spaceId ?? undefined } }),
});

const projectColumns = computed<DataTableColumns<ProjectVO>>(() => [
  {
    title: t("base.props.name"),
    key: "name",
    minWidth: 200,
    sorter: true,
    render: row =>
      h("div", { class: "libci-name-cell" }, [
        renderAvatar({
          name: row.name ?? row.fullPath,
          avatarRef: { kind: "project", id: row.id ?? 0, version: row.avatarRevision },
          size: 22,
        }),
        h("span", {}, row.name ?? "—"),
      ]),
  },
  {
    title: t("base.props.fullPath"),
    key: "fullPath",
    minWidth: 240,
    sorter: true,
    render: row =>
      h("div", { class: "libci-path-cell" }, [
        h(CopyableText, { value: row.fullPath, mono: true, tooltip: t("entity.project.action.copyPath.label") }),
      ]),
  },
  {
    title: t("base.props.space"),
    key: "spaceId",
    width: 180,
    minWidth: 180,
    render: row =>
      h(CopyableText, { value: spacePathOf(row), mono: true, tooltip: t("entity.project.action.copyPath.label") }),
  },
  {
    title: t("base.props.visibility"),
    key: "visibility",
    width: 90,
    minWidth: 90,
    render: row => renderEnumDisplay(ENUMS.visibility, row.visibility),
  },
  {
    title: t("base.props.archived"),
    key: "archived",
    width: 90,
    minWidth: 90,
    render: row => h(EnumDisplay, { options: ENUMS.archived, value: row.archived ?? false, size: "small" }),
  },
  {
    title: t("base.props.rootSpace"),
    key: "rootSpaceId",
    width: 160,
    minWidth: 160,
    render: row =>
      h(CopyableText, { value: rootSpacePathOf(row), mono: true, tooltip: t("entity.project.action.copyPath.label") }),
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
    width: 180,
    minWidth: 180,
    fixed: "right",
    render: row =>
      h("div", { class: "libci-actions libci-actions--compact" }, [
        h(ActionButton, {
          icon: row.archived ? IconLucideArchiveRestore : IconLucideArchive,
          tone: row.archived ? "neutral" : "warning",
          ariaLabel: row.archived ? t("base.action.unarchive.label") : t("base.action.archive.label"),
          tooltip: row.archived ? t("base.action.unarchive.label") : t("base.action.archive.label"),
          action: handleArchive(row),
        }),
        h(ActionButton, {
          tone: "indigo",
          icon: IconLucidePencil,
          ariaLabel: t("base.action.edit.label"),
          tooltip: t("base.action.edit.label"),
          onClick: () => openEdit(row),
        }),
        h(ActionButton, {
          icon: IconLucideUsers,
          tone: "indigo",
          ariaLabel: t("feat.project.member.label"),
          tooltip: t("feat.project.member.label"),
          onClick: () => openMembers(row),
        }),
        h(ActionButton, {
          can: AdminScope.PlatformAdminOnly,
          icon: IconLucideTrash2,
          tone: "danger",
          ariaLabel: t("base.action.delete.label"),
          tooltip: t("base.action.delete.label"),
          action: handleDelete(row),
        }),
      ]),
  },
]);

const showEdit = ref(false);
const activeId = ref<number | null>(null);
const activeName = ref("");
const editedProject = ref<ProjectVO | null>(null);

function openEdit(row: ProjectVO) {
  editedProject.value = row;
  activeId.value = row.id;
  activeName.value = row.name ?? row.fullPath;
  showEdit.value = true;
}

function onProjectSaved() {
  void projectTable.reload();
  dataChange.emit("project");
}

const showMembers = ref(false);

function openMembers(row: ProjectVO) {
  activeId.value = row.id;
  activeName.value = row.name ?? row.fullPath;
  showMembers.value = true;
}

const archiveMutation = useMutation<ProjectVO, void>(
  async row => {
    if (row.archived) {
      await AdminProjectsApi.unarchive({ id: row.id });
    } else {
      await AdminProjectsApi.archive({ id: row.id });
    }
  },
  {
    onSuccess: (_, row) => {
      message({
        kind: "success",
        message: row.archived
          ? t("entity.project.feedback.unarchived.title")
          : t("entity.project.feedback.archived.title"),
      });
      void projectTable.reload();
      dataChange.emit("project");
    },
  },
);

function handleArchive(row: ProjectVO): ActionHandler {
  return async () => {
    if (!(await confirmArchive(row))) {
      return false;
    }
    const result = await archiveMutation.run(row);
    return result.ok;
  };
}

const deleteTarget = ref<ProjectVO | null>(null);
const deleteError = ref<AppError | null>(null);

const removeMutation = useMutation<number, void>(async id => AdminProjectsApi.deleteById({ id }), {
  errorsToCaller: true,
  onSuccess: () => {
    message({ kind: "success", message: t("entity.project.feedback.deleted.title") });
    deleteTarget.value = null;
    deleteError.value = null;
    void projectTable.reload();
    dataChange.emit("project");
  },
});

function handleDelete(row: ProjectVO): ActionHandler {
  return async () => {
    deleteTarget.value = row;
    deleteError.value = null;
  };
}

async function confirmDelete(): Promise<boolean> {
  const target = deleteTarget.value;
  if (!target) {
    return false;
  }
  const result = await removeMutation.run(target.id);
  deleteError.value = result.ok ? null : result.error;
  // The verdict decides whether the modal closes: `undefined` would read as success.
  return result.ok;
}

const showDelete = computed({
  get: () => deleteTarget.value !== null,
  set: (v: boolean) => {
    if (!v) {
      deleteTarget.value = null;
      deleteError.value = null;
    }
  },
});
</script>

<template>
  <section class="libci-page admin-project">
    <PageHeader :desc="t('feat.project.desc')" :title="t('feat.projectList.title')" />

    <div class="libci-panel libci-panel--table">
      <LcTableToolbar :source="projectTable" name="project">
        <LcTableToolbarFilter name="q">
          <KeywordsSearch v-model="projectTable.filters.q" />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="spaceId">
          <SpaceTreeSelect
            v-model="projectTable.filters.spaceId"
            :placeholder="t('feat.project.filters.space.placeholder')"
            clearable
            mode="admin"
            name="project-space-filter"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="visibilities">
          <EnumSelect
            v-model="projectTable.filters.visibilities"
            :options="ENUMS.visibility"
            :placeholder="t('feat.project.filters.visibility.placeholder')"
            clearable
            multiple
            style="width: var(--control-md)"
          />
        </LcTableToolbarFilter>

        <template #actions>
          <ActionButton :icon="IconLucidePlus" tone="brand" @click="openCreateProject">
            {{ t("entity.project.action.create.label") }}
          </ActionButton>
        </template>
      </LcTableToolbar>

      <LcTableView :columns="projectColumns" :source="projectTable">
        <template #empty>
          <span v-if="projectTable.active.value">{{ t("feat.project.empty.noMatch") }}</span>
          <span v-else>{{ t("feat.project.empty.none") }}</span>
        </template>
      </LcTableView>
    </div>

    <AdminProjectSettingsDrawer v-model:show="showEdit" :project="editedProject" @saved="onProjectSaved" />

    <AdminProjectMembersDrawer
      v-model:show="showMembers"
      :project-id="activeId ?? 0"
      :project-name="activeName ?? ''"
    />

    <LcStrictConfirmModal
      v-model:show="showDelete"
      :action="confirmDelete"
      :confirm-label="t('entity.project.action.delete.confirm.label')"
      :confirm-tooltip="t('feat.project.status.disabled.tooltip')"
      :error="deleteError"
      :expected="deleteTarget?.fullPath ?? ''"
      :field-hint="t('entity.project.action.delete.confirm.path.hint')"
      :field-label="t('base.props.fullPath')"
      :icon="IconLucideTrash2"
      :message="t('entity.project.action.delete.confirm.message', { fullPath: deleteTarget?.fullPath })"
      :mismatch-message="t('feat.project.status.pathMismatch.desc')"
      :title="t('entity.project.action.delete.confirm.title')"
    >
      <template v-if="deleteError && deleteTarget" #after-error>
        <div class="libci-form__actions">
          <NButton text type="error" @click="deleteTarget && openMembers(deleteTarget)">
            <IconLucideUsers :size="14" />
            {{ t("entity.project.action.goMembers.label") }}
          </NButton>
        </div>
      </template>
    </LcStrictConfirmModal>
  </section>
</template>

<!-- `.libci-path-cell` is built by `h()` inside an NDataTable column and carries no scope id, so this style must be global. -->
<style>
.libci-path-cell {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  min-width: 0;
}

.libci-path-cell .libci-copyable {
  flex: 1;
  min-width: 0;
}

.libci-path-cell .libci-copyable__text {
  min-width: 0;
}
</style>
