<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { missingContextError } from "@/shared/http/error";
import type { DataTableColumns } from "naive-ui";
import type { MaybeRefOrGetter } from "vue";
import { computed, h, ref, toValue } from "vue";
import type { RunnerFilter, RunnerScope, RunnerTokenVO, RunnerVO } from "@/api/schema";
import type { AccessDecision } from "@/domain/permission";
import type { Page, Pageable } from "@/shared/contract";
import type { Source } from "@/shared/source";
import { useI18n } from "vue-i18n";
import IconLucideEye from "~icons/lucide/eye";
import IconLucideEyeOff from "~icons/lucide/eye-off";
import IconLucideKeyRound from "~icons/lucide/key-round";
import IconLucidePencil from "~icons/lucide/pencil";
import IconLucidePlus from "~icons/lucide/plus";
import IconLucideTrash2 from "~icons/lucide/trash2";
import IconLucideWrench from "~icons/lucide/wrench";
import { AdminSystemRunnersApi, GitRepoRunnersApi, ProjectRunnersApi, SystemRunnersApi } from "@/api";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { useOffsetTableSource } from "@/shared/table/source";
import { AdminScope } from "@/domain/admin-scopes";
import { ENUMS } from "@/components/meta/enums";
import { ProjScope } from "@/domain/project-scopes";
import { useAccessStore } from "@/stores/access";

const props = defineProps<{
  scope: RunnerScope;
  projectId?: MaybeRefOrGetter<number>;
  repoId?: MaybeRefOrGetter<string>;
  maxHeight?: string;
  readonly?: boolean;
}>();
const emit = defineEmits<{
  (e: "reloaded"): void;
}>();

const { message } = useFeedback();
const { t } = useI18n();

interface RunnerListFilter {
  q?: string;
  accessLevel?: RunnerFilter["accessLevel"] | null;
  enabled?: boolean | null;
  locked?: boolean | null;
}

function resolveCan(): { create?: string; manage?: string; delete?: string; token?: string } {
  if (props.scope === "SYSTEM") {
    return {
      create: AdminScope.RunnersCreate,
      manage: AdminScope.RunnersManage,
      delete: AdminScope.RunnersDelete,
      token: AdminScope.RunnersToken,
    };
  }
  // PROJECT and GIT_REPO runners both resolve to the project's role-based manage access on the backend.
  const manage = ProjScope.RunnerManage;
  return {
    create: manage,
    manage,
    delete: manage,
    token: manage,
  };
}

function requireProjectId(): number {
  const id = toValue(props.projectId);
  if (id == null) {
    throw new Error(t("entity.runner.feedback.missingProjectId.message"));
  }
  return id;
}

function requireRepoId(): string {
  const id = toValue(props.repoId);
  if (id == null) {
    throw new Error(t("entity.runner.feedback.missingGitRepoId.message"));
  }
  return id;
}

function searchRunner(page: Pageable, filter: RunnerListFilter): Source<Page<RunnerVO>> {
  const body = {
    q: filter.q || undefined,
    accessLevel: filter.accessLevel ?? undefined,
    enabled: filter.enabled ?? undefined,
    locked: filter.locked ?? undefined,
  };
  if (props.scope === "PROJECT") {
    return ProjectRunnersApi.search({ projectId: requireProjectId(), page, body });
  }
  if (props.scope === "GIT_REPO") {
    return GitRepoRunnersApi.search({ repoId: requireRepoId(), page, body });
  }
  return SystemRunnersApi.search({ page, body });
}

const table = useOffsetTableSource<RunnerVO, RunnerListFilter>({
  rowKey: "id",
  filters: { q: "", accessLevel: null, enabled: null, locked: null },
  initialSize: 20,
  initialSort: ["updatedAt"],
  initialOrder: "desc",
  fetch: ({ page, filter }) => searchRunner(page, filter),
});
const { filters } = table;

const expandedRowKeys = ref<Array<string | number>>([]);

function toggleExpand(row: RunnerVO) {
  const id = row.id ?? 0;
  expandedRowKeys.value = expandedRowKeys.value.includes(id) ? [] : [id];
}

function onExpandedChange(keys: Array<string | number>) {
  expandedRowKeys.value = keys;
}

const alwaysExpandable = () => true;

function renderExpand(row: RunnerVO) {
  return h(RunnerDetailPanel, {
    row,
    scope: props.scope,
    projectId: toValue(props.projectId),
    repoId: toValue(props.repoId),
  });
}

function removeOne(id: number): Promise<void> {
  if (props.scope === "PROJECT") {
    return ProjectRunnersApi.remove({ projectId: requireProjectId(), id });
  }
  if (props.scope === "GIT_REPO") {
    return GitRepoRunnersApi.remove({ repoId: requireRepoId(), id });
  }
  return AdminSystemRunnersApi.remove({ id });
}

const deleteMutation = useMutation<RunnerVO, void>(
  row => {
    if (row.id == null) {
      throw missingContextError("runner delete: missing runner id");
    }
    return removeOne(row.id);
  },
  {
    onSuccess: () => {
      reload();
      message({ kind: "success", message: t("entity.runner.feedback.deletedOne.title") });
      emit("reloaded");
    },
  },
);
const { create: canCreate, manage: canManage, delete: canDelete, token: canToken } = resolveCan();
const access = useAccessStore();

function writeDecision(code?: string): AccessDecision {
  if (props.readonly) {
    return t("feat.projectGitRepoHome.archivedReadonly");
  }
  return code ? access.can(code) || t("base.status.noPermission") : true;
}

const columns = computed<DataTableColumns<RunnerVO>>(() => [
  {
    title: t("base.props.id"),
    key: "id",
    width: 70,
    minWidth: 50,
    render: row => h(CopyableText, { value: String(row.id), mono: true }),
  },
  {
    title: t("entity.runner.props.labelEnabled.label"),
    key: "enabled",
    width: 120,
    minWidth: 120,
    render: row =>
      h("div", { class: "libci-tag-group" }, [
        h(EnumDisplay, { options: ENUMS.enabled, value: row.enabled, size: "small" }),
        ...(row.deregisteredAt
          ? [h(EnumDisplay, { options: ENUMS.runnerMaintenance, value: "DEREGISTERED", size: "small" })]
          : []),
      ]),
  },
  {
    title: t("entity.runner.props.locked.label"),
    key: "locked",
    width: 90,
    minWidth: 90,
    render: row => h(EnumDisplay, { options: ENUMS.locked, value: row.locked, size: "small" }),
  },
  {
    title: t("base.props.name"),
    key: "name",
    width: 160,
    minWidth: 160,
    render: row => h(CopyableText, { value: row.name }),
  },
  {
    title: t("base.props.systemId"),
    key: "systemId",
    width: 160,
    minWidth: 160,
    render: row => h(CopyableText, { value: row.systemId, mono: true }),
  },
  {
    title: t("base.props.accessLevel"),
    key: "accessLevel",
    width: 110,
    minWidth: 110,
    render: row => h(EnumDisplay, { options: ENUMS.runnerAccessLevel, value: row.accessLevel, size: "small" }),
  },
  {
    title: t("base.props.tags"),
    key: "tags",
    width: 180,
    minWidth: 120,
    render: row =>
      h(
        "div",
        { class: "libci-tag-group" },
        (row.tags ?? []).slice(0, 3).map(t => h(ColorTag, { label: t })),
      ),
  },
  {
    title: t("base.props.updatedAt"),
    key: "updatedAt",
    width: 160,
    minWidth: 160,
    sorter: true,
    render: row => h(RelativeTime, { value: row.updatedAt }),
  },
  {
    title: t("base.props.ops"),
    key: "ops",
    width: 220,
    minWidth: 220,
    fixed: "right",
    render: row =>
      h("div", { class: "libci-actions libci-actions--compact" }, [
        h(ActionButton, {
          tone: "info",
          icon: expandedRowKeys.value.includes(row.id ?? 0) ? IconLucideEyeOff : IconLucideEye,
          ariaLabel: expandedRowKeys.value.includes(row.id ?? 0)
            ? t("base.action.collapse.label")
            : t("entity.runner.props.ariaExpand.label"),
          tooltip: expandedRowKeys.value.includes(row.id ?? 0)
            ? t("base.action.collapse.label")
            : t("entity.runner.props.ariaExpand.label"),
          onClick: () => toggleExpand(row),
        }),
        h(ActionButton, {
          tone: "indigo",
          icon: IconLucideWrench,
          ariaLabel: t("entity.runner.props.ariaMaintain.label"),
          tooltip: t("entity.runner.props.ariaMaintain.label"),
          accessDecision: () => writeDecision(canManage),
          onClick: () => openMaintenance(row),
        }),
        h(ActionButton, {
          tone: "warning",
          icon: IconLucideKeyRound,
          ariaLabel: t("entity.runner.props.ariaToken.label"),
          tooltip: t("entity.runner.props.ariaToken.label"),
          accessDecision: () => writeDecision(canToken),
          confirm: true,
          confirmTitle: t("entity.runner.action.rotate.confirm"),
          action: () => {
            if (row.id == null) {
              return Promise.reject(missingContextError("runner token rotation: missing runner id"));
            }
            tokenRunner.value = row;
            return rotateMutation.run(row.id);
          },
        }),
        h(ActionButton, {
          tone: "indigo",
          icon: IconLucidePencil,
          ariaLabel: t("base.action.edit.label"),
          tooltip: t("base.action.edit.label"),
          accessDecision: () => writeDecision(canManage),
          onClick: () => openEdit(row),
        }),
        h(ActionButton, {
          tone: "danger",
          icon: IconLucideTrash2,
          ariaLabel: t("entity.runner.props.ariaDelete.label"),
          tooltip: t("entity.runner.props.ariaDelete.label"),
          accessDecision: () => writeDecision(canDelete),
          confirm: true,
          confirmTitle: t("entity.runner.action.delete.confirm", { name: row.name, id: row.id }),
          action: async () => {
            const result = await deleteMutation.run(row);
            return result.ok;
          },
        }),
      ]),
  },
]);

// Must stay a single drawer instance: two would share the "scope:new" draft slot and collide.
const showRunner = ref(false);
const runnerTarget = ref<RunnerVO | null>(null);

function openCreate() {
  runnerTarget.value = null;
  showRunner.value = true;
}

function openEdit(row: RunnerVO) {
  runnerTarget.value = row;
  showRunner.value = true;
}

const showMaintenance = ref(false);
const maintenanceRunner = ref<RunnerVO | null>(null);

function openMaintenance(row: RunnerVO) {
  maintenanceRunner.value = row;
  showMaintenance.value = true;
}

const showToken = ref(false);
const tokenVO = ref<RunnerTokenVO | null>(null);
const tokenRunner = ref<RunnerVO | null>(null);
const rotateMutation = useMutation<number, RunnerTokenVO>(
  async id => {
    if (props.scope === "PROJECT") {
      return ProjectRunnersApi.rotateToken({ projectId: requireProjectId(), id });
    }
    if (props.scope === "GIT_REPO") {
      return GitRepoRunnersApi.rotateToken({ repoId: requireRepoId(), id });
    }
    return AdminSystemRunnersApi.rotateToken({ id });
  },
  {
    onSuccess: vo => {
      tokenVO.value = vo;
      showToken.value = true;
      message({ kind: "success", message: t("entity.runner.feedback.rotated.title") });
    },
  },
);

function onTokenGenerated(runner: RunnerVO) {
  tokenRunner.value = runner;
  if (runner.id != null) {
    void rotateMutation.run(runner.id);
  }
}

function reload() {
  void table.reload();
}
</script>

<template>
  <div class="libci-fill-col">
    <LcTableToolbar :source="table">
      <LcTableToolbarFilter name="q">
        <KeywordsSearch v-model="filters.q" />
      </LcTableToolbarFilter>
      <LcTableToolbarFilter name="accessLevel">
        <EnumSelect
          v-model="filters.accessLevel"
          :options="ENUMS.runnerAccessLevel"
          :placeholder="t('entity.runner.props.filterAllLevels.label')"
          style="width: var(--control-sm)"
        />
      </LcTableToolbarFilter>
      <LcTableToolbarFilter name="enabled">
        <EnumSelect
          v-model="filters.enabled"
          :options="ENUMS.enabled"
          :placeholder="t('entity.runner.props.filterAllEnabled.label')"
          style="width: var(--control-sm)"
        />
      </LcTableToolbarFilter>
      <LcTableToolbarFilter name="locked">
        <EnumSelect
          v-model="filters.locked"
          :options="ENUMS.locked"
          :placeholder="t('base.action.all.label')"
          style="width: var(--control-sm)"
        />
      </LcTableToolbarFilter>
      <template #actions>
        <ActionButton
          :access-decision="() => writeDecision(canCreate)"
          :icon="IconLucidePlus"
          :label="t('entity.runner.action.register.label')"
          size="medium"
          tone="brand"
          @click="openCreate"
        />
        <slot name="actions" />
      </template>
    </LcTableToolbar>

    <LcTableView
      :columns="columns"
      :expandable="alwaysExpandable"
      :expanded-row-keys="expandedRowKeys"
      :max-height="maxHeight"
      :render-expand="renderExpand"
      :source="table"
      @update:expanded-row-keys="onExpandedChange"
    >
      <template #empty>
        <slot name="empty">
          <span v-if="table.active.value">{{ t("entity.runner.empty.noMatch") }}</span>
          <span v-else>{{ t("entity.runner.empty.none") }}</span>
        </slot>
      </template>
    </LcTableView>

    <RunnerDrawer
      v-model:show="showRunner"
      :project-id="toValue(projectId)"
      :repo-id="toValue(repoId)"
      :runner="runnerTarget"
      :scope="props.scope"
      @saved="reload"
      @token-generated="onTokenGenerated"
    />
    <RunnerMaintenanceDrawer
      v-model:show="showMaintenance"
      :project-id="toValue(projectId)"
      :repo-id="toValue(repoId)"
      :runner="maintenanceRunner"
      :scope="props.scope"
      @saved="reload"
    />
    <RunnerTokenModal v-model:show="showToken" :runner-name="tokenRunner?.name" :token="tokenVO" />
  </div>
</template>
