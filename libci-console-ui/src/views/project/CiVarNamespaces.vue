<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DataTableColumns } from "naive-ui";
import type { CiVarNamespaceBriefVO, CiVarNamespaceFilter } from "@/api/schema";
import type { AccessDecision } from "@/domain/permission";
import { higherPermissionDecision } from "@/domain/permission";
import IconLucidePencil from "~icons/lucide/pencil";

import IconLucidePlus from "~icons/lucide/plus";
import IconLucideTrash2 from "~icons/lucide/trash2";
import { ProjectCiVarNamespacesApi } from "@/api";
import { useProjectScope } from "@/composables";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { useOffsetTableSource } from "@/shared/table/source";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { ENUMS } from "@/components/meta/enums";
import { ProjScope } from "@/domain/project-scopes";
import { useProjectStore } from "@/stores/project";
import CiVarNamespaceDrawer from "@/views/project/components/CiVarNamespaceDrawer.vue";

const { message } = useFeedback();
const projectStore = useProjectStore();
const project = useProjectScope();
const { t } = useI18n();
usePageTitle(() => (projectStore.fullPath ? `${t("base.props.namespaces")} - ${projectStore.fullPath}` : null));
const projectId = computed(() => projectStore.projectId);
const numericProjectId = computed(() => projectId.value ?? -1);

const canManageNamespace = computed<AccessDecision>(() =>
  project.brief?.archived
    ? t("base.status.archivedReadonly")
    : higherPermissionDecision(project.can(ProjScope.ManageSettings), t("base.action.higherPermission.tooltip")),
);

const table = useOffsetTableSource<CiVarNamespaceBriefVO, CiVarNamespaceFilter>({
  rowKey: "id",
  filters: { tier: null },
  initialSize: 20,
  initialSort: ["updatedAt"],
  initialOrder: "desc",
  fetch: ({ page, filter }) => {
    return ProjectCiVarNamespacesApi.search({
      projectId: numericProjectId.value,
      page,
      body: { ...filter, projectId: numericProjectId.value },
    });
  },
});
const { filters } = table;

function renderTier(row: CiVarNamespaceBriefVO) {
  if (!row.tier) {
    return h("span", { class: "libci-muted" }, "—");
  }
  return h(EnumDisplay, { options: ENUMS.tier, value: row.tier, size: "small" });
}

function renderFlags(row: CiVarNamespaceBriefVO) {
  const items: string[] = [];
  if (row.isProtected) {
    items.push("protected");
  }
  if (row.requireApproval) {
    items.push("requireApproval");
  }
  if (!items.length) {
    return h("span", { class: "libci-muted" }, "—");
  }
  return h(
    "div",
    { class: "libci-row-flags" },
    items.map(key => {
      return h(EnumDisplay, { options: ENUMS.namespaceFlag, value: key, size: "small" });
    }),
  );
}

function renderOps(row: CiVarNamespaceBriefVO) {
  return h("div", { class: "libci-actions libci-actions--compact" }, [
    h(ActionButton, {
      icon: IconLucidePencil,
      tone: "indigo",
      accessDecision: () => canManageNamespace.value,
      ariaLabel: t("base.action.edit.label"),
      tooltip: t("base.action.edit.label"),
      onClick: () => openEdit(row),
    }),
    h(ActionButton, {
      icon: IconLucideTrash2,
      tone: "danger",
      accessDecision: () => canManageNamespace.value,
      ariaLabel: t("base.action.delete.label"),
      tooltip: t("base.action.delete.label"),
      confirm: true,
      confirmTitle: t("entity.ciVarNamespace.action.delete.confirm", { name: row.name }),
      action: () => handleRemove(row),
    }),
  ]);
}

const columns = computed<DataTableColumns<CiVarNamespaceBriefVO>>(() => [
  {
    title: t("entity.ciVarNamespace.props.name.label"),
    key: "name",
    minWidth: 140,
    render: row => h("span", { class: "libci-mono" }, row.name),
  },
  { title: t("base.props.tier"), key: "tier", width: 110, minWidth: 90, render: row => renderTier(row) },
  { title: t("base.props.flags"), key: "flags", width: 140, minWidth: 120, render: row => renderFlags(row) },
  {
    title: t("base.props.autoStop"),
    key: "autoStopAt",
    width: 170,
    minWidth: 140,
    render: row => h(RelativeTime, { value: row.autoStopAt }),
  },
  { title: t("base.props.description"), key: "description", minWidth: 160, render: row => row.description ?? "—" },
  {
    title: t("base.props.updatedAt"),
    key: "updatedAt",
    width: 160,
    minWidth: 160,
    render: row => h(RelativeTime, { value: row.updatedAt }),
  },
  {
    title: t("base.props.ops"),
    key: "ops",
    width: 100,
    minWidth: 100,
    fixed: "right",
    render: row => renderOps(row),
  },
]);

const showEdit = ref(false);
const editTarget = ref<CiVarNamespaceBriefVO | null>(null);

function openCreate() {
  editTarget.value = null;
  showEdit.value = true;
}

function openEdit(row: CiVarNamespaceBriefVO) {
  editTarget.value = row;
  showEdit.value = true;
}

function onNamespaceSaved() {
  void table.reload();
}

const removeMutation = useMutation<CiVarNamespaceBriefVO>(
  row => {
    return ProjectCiVarNamespacesApi.remove({ projectId: numericProjectId.value, name: row.name });
  },
  {
    onSuccess: (_data, row) => {
      void table.reload();
      message({ kind: "success", message: t("feat.ciVarNamespaces.feedback.deleted.title", { name: row.name }) });
    },
  },
);

async function handleRemove(row: CiVarNamespaceBriefVO): Promise<boolean> {
  const result = await removeMutation.run(row);
  return result.ok;
}
</script>

<template>
  <section v-if="projectId" class="libci-page">
    <PageHeader :desc="t('feat.ciVarNamespaces.desc')" :title="t('base.props.namespaces')" />

    <div class="libci-panel libci-panel--table">
      <LcTableToolbar :source="table">
        <LcTableToolbarFilter name="tier">
          <EnumSelect
            v-model="filters.tier"
            :options="ENUMS.tier"
            :placeholder="t('base.props.tier')"
            style="width: var(--control-sm)"
          />
        </LcTableToolbarFilter>
        <template #actions>
          <ActionButton
            :access-decision="() => canManageNamespace"
            :icon="IconLucidePlus"
            tone="brand"
            @click="openCreate"
          >
            {{ t("feat.ciVarNamespaces.action.create.label") }}
          </ActionButton>
        </template>
      </LcTableToolbar>

      <LcTableView :columns="columns" :source="table">
        <template #empty>
          <span v-if="table.active.value">{{ t("cmp.state.noMatchNamespace") }}</span>
          <span v-else>{{ t("cmp.state.noNamespace") }}</span>
        </template>
      </LcTableView>
    </div>

    <CiVarNamespaceDrawer v-model:show="showEdit" :namespace="editTarget" @saved="onNamespaceSaved" />
  </section>
</template>
