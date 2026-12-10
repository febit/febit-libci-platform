<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DataTableColumns } from "naive-ui";
import { NTag } from "naive-ui";
import type { GitInstanceAdminVO, GitInstanceKind } from "@/api/schema";
import { nextTick } from "vue";
import IconLucidePencil from "~icons/lucide/pencil";
import IconLucidePlug from "~icons/lucide/plug";
import IconLucidePower from "~icons/lucide/power";
import IconLucidePowerOff from "~icons/lucide/power-off";
import IconLucideZapOff from "~icons/lucide/zap-off";
import IconLucideZap from "~icons/lucide/zap";
import { AdminGitInstancesApi } from "@/api";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { useOffsetTableSource } from "@/shared/table/source";
import { queryEnumValue, queryString } from "@/shared/table/urlSync";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { missingContextError } from "@/shared/http/error";
import { AdminScope } from "@/domain/admin-scopes";
import { ENUMS } from "@/components/meta/enums";
import AdminGitInstanceCreateDrawer from "@/views/admin/components/AdminGitInstanceCreateDrawer.vue";
import AdminGitInstanceEditDrawer from "@/views/admin/components/AdminGitInstanceEditDrawer.vue";

const { t } = useI18n();

usePageTitle(() => t("feat.gitInstance.title"));

const { message } = useFeedback();

interface GitInstanceFilter {
  q: string;
  kind: GitInstanceKind | null;
  enabled: boolean | null;
}

function readBool(value: Parameters<typeof queryString>[0]): boolean | undefined {
  const text = queryString(value);
  return text === "true" ? true : text === "false" ? false : undefined;
}

const gitTable = useOffsetTableSource<GitInstanceAdminVO, GitInstanceFilter>({
  rowKey: "id",
  filters: { q: "", kind: null, enabled: null },
  initialSort: ["id"],
  url: {
    nav: true,
    read: query => {
      const out: Partial<GitInstanceFilter> = {};
      const q = queryString(query.q);
      const kind = queryEnumValue(query.kind, ENUMS.gitInstanceKind);
      const enabled = readBool(query.enabled);
      if (q) {
        out.q = q;
      }
      if (kind) {
        out.kind = kind;
      }
      if (enabled !== undefined) {
        out.enabled = enabled;
      }
      return out;
    },
    write: filter => ({
      q: filter.q || undefined,
      kind: filter.kind ?? undefined,
      enabled: filter.enabled == null ? undefined : String(filter.enabled),
    }),
  },
  fetch: ({ page, filter }) =>
    AdminGitInstancesApi.search({
      page,
      body: {
        q: filter.q || undefined,
        kind: filter.kind ?? undefined,
        enabled: filter.enabled ?? undefined,
      },
    }),
});

const showCreate = ref(false);
const showEdit = ref(false);
const editTarget = ref<GitInstanceAdminVO | null>(null);
const editFromCreate = ref(false);

function openCreate() {
  showCreate.value = true;
}

function openEdit(row: GitInstanceAdminVO) {
  editTarget.value = row;
  editFromCreate.value = false;
  showEdit.value = true;
}

function onCreated(instance: GitInstanceAdminVO) {
  editTarget.value = instance;
  editFromCreate.value = true;
  showCreate.value = false;
  void gitTable.reload();
  void nextTick(() => {
    showEdit.value = true;
  });
}

function onInstanceSaved() {
  void gitTable.reload();
}

function onFlowCompleted() {
  editFromCreate.value = false;
}

const toggle = useMutation<{ id: string; enabled: boolean }, void>(
  ({ id, enabled }) => (enabled ? AdminGitInstancesApi.enable({ id }) : AdminGitInstancesApi.disable({ id })),
  {
    onSuccess: (_data, { enabled }) => {
      message({
        kind: "success",
        message: t(
          enabled ? "entity.gitInstance.feedback.enabled.title" : "entity.gitInstance.feedback.disabled.title",
        ),
      });
      void gitTable.reload();
    },
  },
);

const quickToggle = useMutation<{ id: string; enabled: boolean }, void>(
  ({ id, enabled }) =>
    enabled ? AdminGitInstancesApi.enableQuickLink({ id }) : AdminGitInstancesApi.disableQuickLink({ id }),
  {
    onSuccess: (_data, { enabled }) => {
      message({
        kind: "success",
        message: t(
          enabled
            ? "entity.gitInstance.feedback.quickLinkEnabled.title"
            : "entity.gitInstance.feedback.quickLinkDisabled.title",
        ),
      });
      void gitTable.reload();
    },
  },
);

function handleToggle(row: GitInstanceAdminVO, enabled: boolean) {
  return async (): Promise<boolean> => {
    if (row.id == null) {
      throw missingContextError("git instance toggle: missing id");
    }
    const result = await toggle.run({ id: String(row.id), enabled });
    return result.ok;
  };
}

function handleQuickToggle(row: GitInstanceAdminVO, enabled: boolean) {
  return async (): Promise<boolean> => {
    if (row.id == null) {
      throw missingContextError("git instance quick link toggle: missing id");
    }
    const result = await quickToggle.run({ id: String(row.id), enabled });
    return result.ok;
  };
}

const columns = computed<DataTableColumns<GitInstanceAdminVO>>(() => [
  {
    title: t("base.props.status"),
    key: "enabled",
    width: 90,
    minWidth: 90,
    render: row => h(EnumDisplay, { options: ENUMS.enabled, value: row.enabled, size: "small" }),
  },
  {
    title: t("entity.gitInstance.props.quickLinkEnabled.label"),
    key: "quickLinkEnabled",
    width: 90,
    minWidth: 90,
    render: row =>
      h(
        NTag,
        { size: "small", round: true, type: row.quickLinkEnabled ? "success" : "default" },
        {
          default: () =>
            t(
              row.quickLinkEnabled
                ? "entity.gitInstance.props.quickLinkEnabled.on"
                : "entity.gitInstance.props.quickLinkEnabled.off",
            ),
        },
      ),
  },
  {
    title: t("base.props.kind"),
    key: "kind",
    width: 120,
    minWidth: 120,
    render: row => h(EnumDisplay, { options: ENUMS.gitInstanceKind, value: row.kind, size: "small", round: true }),
  },
  { title: t("base.props.name"), key: "name", minWidth: 160, render: row => h(CopyableText, { value: row.name }) },
  {
    title: t("base.props.slug"),
    key: "slug",
    minWidth: 160,
    render: row => h(CopyableText, { value: row.slug, mono: true }),
  },
  {
    title: t("entity.gitInstance.props.cmdbUid.label"),
    key: "cmdbUid",
    width: 140,
    minWidth: 140,
    render: row => h(CopyableText, { value: row.cmdbUid, mono: true }),
  },
  {
    title: t("base.props.description"),
    key: "description",
    minWidth: 180,
    render: row => row.description ?? "—",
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
    width: 130,
    minWidth: 130,
    fixed: "right",
    render: row =>
      h("div", { class: "libci-actions libci-actions--compact" }, [
        h(ActionButton, {
          icon: row.enabled ? IconLucidePower : IconLucidePowerOff,
          tone: row.enabled ? "warning" : "lime",
          can: AdminScope.GitInstancesManage,
          confirm: true,
          confirmTitle: row.enabled
            ? t("entity.gitInstance.action.disable.confirm")
            : t("entity.gitInstance.action.enable.confirm"),
          ariaLabel: row.enabled ? t("base.action.disable.tooltip") : t("base.action.enable.tooltip"),
          tooltip: row.enabled ? t("base.action.disable.tooltip") : t("base.action.enable.tooltip"),
          action: handleToggle(row, !row.enabled),
        }),
        h(ActionButton, {
          icon: row.quickLinkEnabled ? IconLucideZap : IconLucideZapOff,
          tone: row.quickLinkEnabled ? "warning" : "lime",
          can: AdminScope.GitInstancesManage,
          confirm: true,
          confirmTitle: row.quickLinkEnabled
            ? t("entity.gitInstance.action.quickLinkDisable.confirm")
            : t("entity.gitInstance.action.quickLinkEnable.confirm"),
          disabled: !row.quickLinkEnabled && !row.quickLinkReady,
          disabledTooltip: t("entity.gitInstance.action.quickLinkEnable.hint"),
          ariaLabel: row.quickLinkEnabled
            ? t("entity.gitInstance.action.quickLinkDisable.tooltip")
            : t("entity.gitInstance.action.quickLinkEnable.tooltip"),
          tooltip: row.quickLinkEnabled
            ? t("entity.gitInstance.action.quickLinkDisable.tooltip")
            : t("entity.gitInstance.action.quickLinkEnable.tooltip"),
          action: handleQuickToggle(row, !row.quickLinkEnabled),
        }),
        h(ActionButton, {
          icon: IconLucidePencil,
          tone: "indigo",
          can: AdminScope.GitInstancesUpdate,
          ariaLabel: t("base.action.edit.label"),
          tooltip: t("base.action.edit.label"),
          onClick: () => openEdit(row),
        }),
      ]),
  },
]);
</script>

<template>
  <section class="libci-page admin-git-instance">
    <PageHeader :desc="t('feat.gitInstance.desc')" :title="t('feat.gitInstance.title')" />

    <div class="libci-panel libci-panel--table">
      <LcTableToolbar :source="gitTable" name="git-instance">
        <LcTableToolbarFilter name="q">
          <KeywordsSearch v-model="gitTable.filters.q" />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="kind">
          <EnumSelect
            v-model="gitTable.filters.kind"
            :options="ENUMS.gitInstanceKind"
            :placeholder="t('feat.gitInstance.filters.kind.placeholder')"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="enabled">
          <EnumSelect
            v-model="gitTable.filters.enabled"
            :options="ENUMS.enabled"
            :placeholder="t('feat.gitInstance.filters.enabled.placeholder')"
            style="width: var(--control-sm)"
          />
        </LcTableToolbarFilter>

        <template #actions>
          <ActionButton :can="AdminScope.GitInstancesCreate" :icon="IconLucidePlug" tone="brand" @click="openCreate">
            {{ t("base.action.connect.label") }}
          </ActionButton>
        </template>
      </LcTableToolbar>

      <LcTableView :columns="columns" :source="gitTable">
        <template #empty>
          <span v-if="gitTable.active.value">{{ t("feat.gitInstance.empty.noMatch") }}</span>
          <span v-else>{{ t("feat.gitInstance.empty.none") }}</span>
        </template>
      </LcTableView>
    </div>

    <AdminGitInstanceCreateDrawer v-model:show="showCreate" @created="onCreated" />
    <AdminGitInstanceEditDrawer
      v-model:show="showEdit"
      :from-create="editFromCreate"
      :instance="editTarget"
      @saved="onInstanceSaved"
      @flow-completed="onFlowCompleted"
    />
  </section>
</template>
