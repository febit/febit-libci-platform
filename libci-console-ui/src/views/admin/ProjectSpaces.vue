<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DataTableColumns } from "naive-ui";
import { NModal } from "naive-ui";
import type { ProjectSpaceVO, Visibility } from "@/api/schema";
import type { SpaceNode as SpaceNodeT } from "@/domain/space-tree";
import { buildAndFilterSpaceTree } from "@/domain/space-tree";
import { computed, ref } from "vue";

import { useI18n } from "vue-i18n";
import IconLucidePencil from "~icons/lucide/pencil";
import IconLucidePlus from "~icons/lucide/plus";
import IconLucideUsers from "~icons/lucide/users";
import IconLucideFolderInput from "~icons/lucide/folder-input";
import IconLucideTrash2 from "~icons/lucide/trash2";
import { AdminProjectSpacesApi } from "@/api";
import { useCreateWizard } from "@/composables";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { useListTableSource } from "@/shared/table/source";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import AdminSpaceMoveDrawer from "@/views/admin/components/AdminSpaceMoveDrawer.vue";
import { ENUMS } from "@/components/meta/enums";
import { renderEnumDisplay } from "@/shared/components/enum/renderEnumDisplay";
import AdminSpaceEditDrawer from "@/views/admin/components/AdminSpaceEditDrawer.vue";
import AdminSpaceMembersDrawer from "@/views/admin/components/AdminSpaceMembersDrawer.vue";

type SpaceNode = SpaceNodeT<ProjectSpaceVO>;

const { t } = useI18n();
usePageTitle(() => t("feat.space.title"));

const tree = useListTableSource<SpaceNode, { q: string; visibilities: Visibility[] }>({
  rowKey: "id",
  filters: { q: "", visibilities: [] as Visibility[] },
  fetch: ({ filter }) => {
    const q = filter.q ?? "";
    const visibilities = filter.visibilities ?? [];
    return AdminProjectSpacesApi.list({}).map(full => buildAndFilterSpaceTree(full, q, visibilities));
  },
});

const showCreate = ref(false);
const createParentId = ref<number | null>(null);

function openCreate() {
  createParentId.value = null;
  showCreate.value = true;
}

function openCreateChild(row: SpaceNode) {
  createParentId.value = row.id;
  showCreate.value = true;
}

const { open: openCreateWizard } = useCreateWizard();

function openCreateProject(row: SpaceNode) {
  openCreateWizard({ target: "project", parentId: row.id, mode: "admin" });
}

function onCreated() {
  void tree.reload();
}

const showEdit = ref(false);
const editedSpace = ref<ProjectSpaceVO | null>(null);

function openEdit(row: ProjectSpaceVO) {
  editedSpace.value = row;
  showEdit.value = true;
}

function onSpaceSaved() {
  void tree.reload();
}

const editId = ref<number | null>(null);
const showMembers = ref(false);

function openMemberManage(row: SpaceNode) {
  editedSpace.value = {
    ...row,
    name: row.name ?? "",
    description: row.description ?? "",
    parentId: row.parentId,
  };
  editId.value = row.id;
  showMembers.value = true;
}

const { message } = useFeedback();

const showMove = ref(false);
const moveTarget = ref<ProjectSpaceVO | null>(null);

function openMove(row: SpaceNode) {
  moveTarget.value = {
    ...row,
    name: row.name ?? "",
    description: row.description ?? "",
    parentId: row.parentId,
  };
  showMove.value = true;
}

function onMoved() {
  void tree.reload();
}

const showDelete = ref(false);
const deleteTarget = ref<SpaceNode | null>(null);

const deleteMutation = useMutation(({ id }: { id: number }) => AdminProjectSpacesApi.remove({ id }), {
  errorsToCaller: true,
  onSuccess: () => {
    showDelete.value = false;
    message({ kind: "success", message: t("feat.space.delete.feedback.deleted.title") });
    void tree.reload();
  },
});

function openDelete(row: SpaceNode) {
  deleteTarget.value = row;
  showDelete.value = true;
}

async function confirmDelete() {
  const target = deleteTarget.value;
  if (!target) {
    return;
  }
  const result = await deleteMutation.run({ id: target.id });
  if (!result.ok) {
    throw result.error;
  }
}

const spaceColumns = computed<DataTableColumns<SpaceNode>>(() => [
  { title: t("base.props.name"), key: "name", minWidth: 200, render: row => row.name ?? "—" },
  {
    title: t("base.props.id"),
    key: "id",
    width: 90,
    minWidth: 90,
    render: row => h(CopyableText, { value: String(row.id), mono: true }),
  },
  {
    title: t("base.props.visibility"),
    key: "visibility",
    width: 90,
    minWidth: 90,
    render: row => renderEnumDisplay(ENUMS.visibility, row.visibility),
  },
  {
    title: t("base.props.fullPath"),
    key: "fullPath",
    minWidth: 260,
    render: row =>
      h(CopyableText, { value: row.fullPath, mono: true, tooltip: t("entity.project.action.copyPath.label") }),
  },
  {
    title: t("base.props.updatedAt"),
    key: "updatedAt",
    width: 140,
    minWidth: 140,
    render: row => h(RelativeTime, { value: row.updatedAt }),
  },
  {
    title: t("base.props.ops"),
    key: "ops",
    width: 300,
    minWidth: 300,
    fixed: "right",
    render: row =>
      h("div", { class: "libci-actions libci-actions--compact" }, [
        h(ActionButton, { label: t("feat.space.createChild"), tone: "brand", onClick: () => openCreateChild(row) }),
        h(ActionButton, {
          label: t("feat.space.createProject"),
          tone: "brand",
          onClick: () => openCreateProject(row),
        }),
        h(ActionButton, {
          icon: IconLucideUsers,
          tone: "indigo",
          ariaLabel: t("feat.space.member.label"),
          tooltip: t("feat.space.member.label"),
          onClick: () => openMemberManage(row),
        }),
        h(ActionButton, {
          icon: IconLucideFolderInput,
          tone: "indigo",
          ariaLabel: t("feat.space.move.label"),
          tooltip: t("feat.space.move.label"),
          onClick: () => openMove(row),
        }),
        h(ActionButton, {
          tone: "indigo",
          icon: IconLucidePencil,
          ariaLabel: t("base.action.edit.label"),
          tooltip: t("base.action.edit.label"),
          onClick: () => openEdit(row),
        }),
        h(ActionButton, {
          icon: IconLucideTrash2,
          tone: "danger",
          ariaLabel: t("feat.space.delete.label"),
          tooltip: t("feat.space.delete.label"),
          onClick: () => openDelete(row),
        }),
      ]),
  },
]);
</script>

<template>
  <section class="libci-page admin-space">
    <PageHeader :desc="t('feat.space.desc')" :title="t('feat.space.title')" />

    <div class="libci-panel libci-panel--table">
      <LcTableToolbar :source="tree">
        <LcTableToolbarFilter name="q">
          <KeywordsSearch v-model="tree.filters.q" />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="visibilities">
          <EnumSelect
            v-model="tree.filters.visibilities"
            :options="ENUMS.visibility"
            :placeholder="t('feat.space.filters.visibility.placeholder')"
            clearable
            multiple
            style="width: var(--control-md)"
          />
        </LcTableToolbarFilter>

        <template #actions>
          <ActionButton :icon="IconLucidePlus" tone="brand" @click="openCreate">
            {{ t("feat.space.createSpace") }}
          </ActionButton>
        </template>
      </LcTableToolbar>

      <LcTableView :columns="spaceColumns" :default-expand-all="true" :source="tree">
        <template #empty>
          <span v-if="tree.active.value">{{ t("feat.space.empty.noMatch") }}</span>
          <span v-else>{{ t("feat.space.empty.none") }}</span>
        </template>
      </LcTableView>
    </div>

    <SpaceCreateDrawer
      v-model:show="showCreate"
      :parent-id="createParentId"
      lockable
      mode="admin"
      @created="onCreated"
    />

    <AdminSpaceEditDrawer v-model:show="showEdit" :space="editedSpace" @saved="onSpaceSaved" />

    <AdminSpaceMembersDrawer v-model:show="showMembers" :space-id="editId ?? 0" :space-name="editedSpace?.name ?? ''" />

    <AdminSpaceMoveDrawer v-model:show="showMove" :space="moveTarget" @saved="onMoved" />

    <NModal v-model:show="showDelete" :mask-closable="false" :title="t('feat.space.delete.title')">
      <div class="libci-form-sections">
        <p>{{ t("feat.space.delete.confirm") }}</p>
      </div>
      <template #footer>
        <ActionButton :action="confirmDelete" tone="danger">
          {{ t("base.action.confirm.label") }}
        </ActionButton>
        <ActionButton tone="neutral" @click="showDelete = false">
          {{ t("base.action.cancel.label") }}
        </ActionButton>
      </template>
    </NModal>
  </section>
</template>
