<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DataTableColumns } from "naive-ui";
import { NTag } from "naive-ui";
import type { CiVariableFilter, CiVariableScope } from "@/api/schema";
import { UNIVERSAL_VAR_NAMESPACE } from "@/api/schema";
import type { CiVariableRow } from "@/components/business/ciVariable";
import type { AccessDecision } from "@/domain/permission";
import { higherPermissionDecision } from "@/domain/permission";
import type { Page } from "@/shared/contract";
import { computed, h, ref } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideEye from "~icons/lucide/eye";
import IconLucideEyeOff from "~icons/lucide/eye-off";
import IconLucidePencil from "~icons/lucide/pencil";
import IconLucidePlus from "~icons/lucide/plus";
import IconLucideTrash2 from "~icons/lucide/trash2";
import { AdminSystemCiVariablesApi, GitRepoCiVariablesApi, ProjectCiVariablesApi, SystemCiVariablesApi } from "@/api";
import { useProjectScope } from "@/composables";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { useOffsetTableSource } from "@/shared/table/source";
import { AdminScope } from "@/domain/admin-scopes";
import { ENUMS } from "@/components/meta/enums";
import { ProjScope } from "@/domain/project-scopes";
import { fromPromise } from "@/shared/source";
import { useAccessStore } from "@/stores/access";

defineOptions({ name: "CiVariableTable" });

const props = defineProps<{
  scope: CiVariableScope;
  repoId?: string;
  readonly?: boolean;
}>();

const project = useProjectScope();
const access = useAccessStore();
const { message } = useFeedback();
const { t } = useI18n();

const projectId = computed(() => project.brief?.id ?? 0);
const isRepo = computed(() => props.scope === "GIT_REPO");
const isSystem = computed(() => props.scope === "SYSTEM");

const canManage = computed(() => {
  if (isSystem.value) {
    return true;
  }
  return project.can(isRepo.value ? ProjScope.GitRepoManageVars : ProjScope.ManageVariables);
});
const manageVarsDecision = computed<AccessDecision>(() =>
  props.readonly
    ? t("feat.projectGitRepoHome.archivedReadonly")
    : higherPermissionDecision(canManage.value, t("base.action.higherPermission.tooltip")),
);

const table = useOffsetTableSource<
  CiVariableRow,
  { q: string; namespace: string | null; kind: string | null; masked: boolean | null; revealAll: boolean }
>({
  rowKey: "id",
  filters: { q: "", namespace: null, kind: null, masked: null, revealAll: false },
  initialSort: ["updatedAt"],
  initialOrder: "desc",
  fetch: ({ page, filter }) => {
    const body: CiVariableFilter = {
      key: filter.q || undefined,
      namespace: filter.namespace ?? undefined,
      kind: (filter.kind as "ENV" | "FILE") || undefined,
      masked: filter.masked ?? undefined,
      // Backend-enforced: unmasked requires manage_variables, and hidden variables never return plaintext.
      unmasked: filter.revealAll ? true : undefined,
    };
    if (isSystem.value) {
      return SystemCiVariablesApi.search({ page, body });
    }
    if (isRepo.value) {
      if (!props.repoId) {
        return fromPromise(
          Promise.resolve({ rows: [], meta: { total: 0, page: 1, size: page.size } } as Page<CiVariableRow>),
        );
      }
      return GitRepoCiVariablesApi.search({ repoId: props.repoId, page, body });
    }
    return ProjectCiVariablesApi.search({ projectId: projectId.value, page, body });
  },
});
const { filters } = table;

const removeMutation = useMutation<{ key: string; namespace: string }, void>(
  v => {
    if (isSystem.value) {
      return AdminSystemCiVariablesApi.remove({ key: v.key, namespace: v.namespace });
    }
    if (isRepo.value) {
      if (!props.repoId) {
        return Promise.reject(new Error(t("cmp.ciVariable.feedback.errorNoGitRepo.title")));
      }
      return GitRepoCiVariablesApi.remove({ repoId: props.repoId, key: v.key, namespace: v.namespace });
    }
    return ProjectCiVariablesApi.remove({ projectId: projectId.value, key: v.key, namespace: v.namespace });
  },
  {
    onSuccess: () => {
      void table.reload();
      message({ kind: "success", message: t("cmp.ciVariable.feedback.deleted.title") });
    },
  },
);

async function removeSource(row: CiVariableRow): Promise<boolean> {
  const result = await removeMutation.run({ key: row.key, namespace: row.namespace ?? "" });
  return result.ok;
}

function renderFlags(row: CiVariableRow) {
  const items: Array<{ label: string; type: "default" | "warning" | "error" }> = [];
  if (row.isProtected) {
    items.push({ label: t("cmp.ciVariable.props.protected.label"), type: "warning" });
  }
  if (row.isMasked) {
    items.push({ label: t("cmp.ciVariable.props.masked.label"), type: "default" });
  }
  if (row.isRaw) {
    items.push({ label: t("cmp.ciVariable.props.raw.label"), type: "default" });
  }
  if (row.isHidden) {
    items.push({ label: t("cmp.ciVariable.status.hidden.label"), type: "error" });
  }
  if (!items.length) {
    return h("span", { class: "libci-muted" }, "—");
  }
  return h(
    "div",
    { class: "libci-row-flags" },
    items.map(it => h(NTag, { size: "small", type: it.type, bordered: true }, () => it.label)),
  );
}

function renderValue(row: CiVariableRow) {
  if (row.isHidden) {
    return h("span", { class: "libci-mono" }, "🚫");
  }
  if (row.rawValue != null) {
    const highRisk = row.isMasked || row.isRaw;
    return h(CopyableText, {
      value: row.rawValue,
      mono: true,
      tone: highRisk ? "danger" : "default",
      tooltip: t("cmp.ciVariable.action.copy.value.tooltip"),
    });
  }
  return h(NTag, { size: "small", type: "default" }, () => "••••");
}

function renderOps(row: CiVariableRow) {
  const editCan = isSystem.value ? AdminScope.SysVarsUpdate : undefined;
  const deleteCan = isSystem.value ? AdminScope.SysVarsDelete : undefined;
  return h("div", { class: "libci-actions libci-actions--compact" }, [
    h(ActionButton, {
      icon: IconLucidePencil,
      tone: "indigo",
      ariaLabel: t("base.action.edit.label"),
      tooltip: t("base.action.edit.label"),
      can: editCan,
      accessDecision: () => manageVarsDecision.value,
      onClick: () => openEdit(row),
    }),
    h(ActionButton, {
      icon: IconLucideTrash2,
      tone: "danger",
      ariaLabel: t("base.action.delete.label"),
      tooltip: t("base.action.delete.label"),
      can: deleteCan,
      accessDecision: () => manageVarsDecision.value,
      confirm: true,
      confirmTitle: isSystem.value
        ? t("cmp.ciVariable.action.delete.confirm.system", {
            key: row.key,
            namespace: row.namespace || "—",
          })
        : t("cmp.ciVariable.action.delete.confirm.message", { key: row.key }),
      action: () => removeSource(row),
    }),
  ]);
}

const columns = computed<DataTableColumns<CiVariableRow>>(() => [
  {
    title: t("base.props.type"),
    key: "kind",
    width: 80,
    minWidth: 80,
    render: row => h(EnumDisplay, { options: ENUMS.ciVariableKind, value: row.kind, size: "small" }),
  },
  {
    title: t("base.props.namespace"),
    key: "namespace",
    width: 90,
    minWidth: 80,
    render: row => (row.namespace ? h("span", {}, row.namespace) : h("span", { class: "libci-muted" }, "—")),
  },
  {
    title: t("base.props.key"),
    key: "key",
    minWidth: 100,
    render: row =>
      h(CopyableText, { value: row.key, mono: true, tooltip: t("cmp.ciVariable.action.copy.key.tooltip") }),
  },
  { title: t("base.props.value"), key: "value", minWidth: 160, render: row => renderValue(row) },
  { title: t("base.props.flags"), key: "flags", width: 120, minWidth: 100, render: row => renderFlags(row) },
  {
    title: t("base.props.updatedAt"),
    key: "updatedAt",
    width: 160,
    minWidth: 160,
    render: row => h(RelativeTime, { value: row.updatedAt }),
  },
  { title: t("base.props.description"), key: "description", minWidth: 160, render: row => row.description ?? "—" },
  {
    title: t("base.props.ops"),
    key: "ops",
    width: 100,
    minWidth: 100,
    fixed: "right",
    render: row => renderOps(row),
  },
]);

const showUpsert = ref(false);
const upsertVariable = ref<CiVariableRow | null>(null);

function openCreate() {
  upsertVariable.value = null;
  showUpsert.value = true;
}

function openEdit(row: CiVariableRow) {
  upsertVariable.value = row;
  showUpsert.value = true;
}

function onVariableSaved() {
  void table.reload();
}

const revealCan = computed(() => (isSystem.value ? access.can(AdminScope.SysVarsReveal) : true));
const createDecision = computed<AccessDecision>(() => {
  if (isSystem.value) {
    return higherPermissionDecision(access.can(AdminScope.SysVarsCreate), t("base.action.higherPermission.tooltip"));
  }
  return manageVarsDecision.value;
});
</script>

<template>
  <div class="libci-fill-col">
    <LcTableToolbar :source="table">
      <LcTableToolbarFilter name="q">
        <KeywordsSearch v-model="filters.q" />
      </LcTableToolbarFilter>
      <LcTableToolbarFilter name="namespace">
        <VarNamespaceSelect
          v-if="!isSystem"
          v-model="filters.namespace"
          :leading-option="t('cmp.ciVariable.props.namespace.optionAll')"
          :leading-option-value="UNIVERSAL_VAR_NAMESPACE"
          :placeholder="t('cmp.ciVariable.filters.namespace.placeholder')"
          style="width: var(--control-sm)"
        />
        <NInput
          v-else
          v-model:value="filters.namespace"
          :placeholder="t('cmp.ciVariable.filters.namespace.placeholder')"
          clearable
          style="width: var(--control-sm)"
        />
      </LcTableToolbarFilter>
      <LcTableToolbarFilter name="kind">
        <EnumSelect
          v-model="filters.kind"
          :options="ENUMS.ciVariableKind"
          :placeholder="t('cmp.ciVariable.filters.kind.placeholder')"
          style="width: var(--control-sm)"
        />
      </LcTableToolbarFilter>
      <LcTableToolbarFilter name="masked">
        <EnumSelect
          v-model="filters.masked"
          :options="ENUMS.masked"
          :placeholder="t('cmp.ciVariable.filters.masked.placeholder')"
          style="width: var(--control-sm)"
        />
      </LcTableToolbarFilter>
      <template #actions>
        <ActionButton
          :access-decision="() => revealCan"
          :action="
            async () => {
              filters.revealAll = !filters.revealAll;
            }
          "
          :confirm="!filters.revealAll"
          :confirm-title="filters.revealAll ? undefined : t('cmp.ciVariable.action.reveal.confirm.title')"
          :icon="filters.revealAll ? IconLucideEyeOff : IconLucideEye"
          size="medium"
          tone="sky"
        >
          {{
            filters.revealAll
              ? t("cmp.ciVariable.action.reveal.hide.label")
              : t("cmp.ciVariable.action.reveal.show.label")
          }}
        </ActionButton>
        <ActionButton
          :access-decision="() => createDecision"
          :icon="IconLucidePlus"
          size="medium"
          tone="brand"
          @click="openCreate"
        >
          {{ t("cmp.ciVariable.action.add.label") }}
        </ActionButton>
      </template>
    </LcTableToolbar>

    <LcTableView
      :columns="columns"
      :initial-size="20"
      :initial-sort="['updatedAt']"
      :source="table"
      initial-order="desc"
    >
      <template #empty>
        <span v-if="isRepo && !repoId">{{ t("cmp.ciVariable.empty.noGitRepo") }}</span>
        <span v-else-if="filters.q || filters.namespace || filters.kind || filters.masked != null">
          {{ t("cmp.ciVariable.empty.noMatch") }}
        </span>
        <span v-else>{{ t("cmp.ciVariable.empty.none") }}</span>
      </template>
    </LcTableView>
  </div>

  <CiVariableDrawer
    v-model:show="showUpsert"
    :project-id="projectId"
    :repo-id="repoId"
    :scope="scope"
    :variable="upsertVariable"
    @saved="onVariableSaved"
  />
</template>
