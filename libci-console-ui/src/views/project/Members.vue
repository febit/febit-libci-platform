<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DataTableColumns } from "naive-ui";
import type { ProjectMemberFilter, ProjectMemberVO } from "@/api/schema";
import type { AccessDecision } from "@/domain/permission";
import { higherPermissionDecision } from "@/domain/permission";
import { missingContextError } from "@/shared/http/error";
import IconLucidePencil from "~icons/lucide/pencil";

import IconLucidePlus from "~icons/lucide/plus";
import IconLucideTrash2 from "~icons/lucide/trash-2";
import { ProjectMembersApi } from "@/api";
import { useProjectScope } from "@/composables";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { useOffsetTableSource } from "@/shared/table/source";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { ENUMS } from "@/components/meta/enums";
import { ProjScope } from "@/domain/project-scopes";
import { useAccountBriefStore } from "@/stores/accountBrief";
import { useProjectStore } from "@/stores/project";

const projectStore = useProjectStore();
const project = useProjectScope();
const accountBriefs = useAccountBriefStore();
const { message } = useFeedback();
const { t } = useI18n();
const projectId = computed(() => projectStore.projectId);
const numericProjectId = computed(() => projectId.value ?? 0);

const showInvite = ref(false);
const showEdit = ref(false);
const currentEdit = ref<ProjectMemberVO | null>(null);

usePageTitle(() => (projectStore.fullPath ? `${t("feat.nav.members")} - ${projectStore.fullPath}` : null));

const canManageMembers = computed<AccessDecision>(() =>
  project.brief?.archived
    ? t("base.status.archivedReadonly")
    : higherPermissionDecision(project.can(ProjScope.ManageMembers), t("base.action.higherPermission.tooltip")),
);

const table = useOffsetTableSource<ProjectMemberVO, ProjectMemberFilter>({
  rowKey: "id",
  filters: { roles: [] },
  initialSize: 20,
  fetch: ({ page, filter }) => {
    return ProjectMembersApi.search({ projectId: numericProjectId.value, page, body: filter }).tap(page => {
      void accountBriefs.ensure(page.rows.map(r => r.accountId).filter((id): id is number => id != null));
    });
  },
});
const { filters } = table;

function onInvited() {
  void table.reload();
  message({ kind: "success", message: t("feat.member.feedback.added.title") });
  showInvite.value = false;
}

function openEdit(row: ProjectMemberVO) {
  currentEdit.value = row;
  showEdit.value = true;
}

function onEdited() {
  void table.reload();
  message({ kind: "success", message: t("feat.member.feedback.roleUpdated.title") });
  currentEdit.value = null;
}

const removeMutation = useMutation<number, void>(
  async accountId => {
    return ProjectMembersApi.remove({ projectId: numericProjectId.value, accountId });
  },
  {
    onSuccess: () => {
      void table.reload();
      message({ kind: "success", message: t("feat.member.feedback.removed.title") });
    },
  },
);

async function handleRemove(row: ProjectMemberVO): Promise<boolean> {
  if (row.accountId == null) {
    throw missingContextError("member remove: missing accountId");
  }
  const result = await removeMutation.run(row.accountId);
  return result.ok;
}

function fmtAccount(row: ProjectMemberVO): string {
  const accountId = row.accountId;
  const acc = accountBriefs.byId(accountId);
  return acc?.displayName || acc?.username || (accountId != null ? `#${accountId}` : "—");
}

const columns = computed<DataTableColumns<ProjectMemberVO>>(() => [
  {
    title: t("base.props.user"),
    key: "account",
    minWidth: 240,
    render: row => {
      const acc = accountBriefs.byId(row.accountId);
      return h(
        "div",
        {},
        [
          h("div", { class: "libci-cell-strong" }, fmtAccount(row)),
          acc?.username ? h("div", { class: "libci-cell-sub" }, acc.username) : null,
        ].filter(Boolean) as ReturnType<typeof h>[],
      );
    },
  },
  {
    title: t("base.props.role"),
    key: "roles",
    minWidth: 180,
    render: row => {
      const roles = row.roles ?? [];
      if (roles.length === 0) {
        return h("span", { class: "libci-cell-sub" }, "—");
      }
      return h(
        "div",
        { class: "libci-actions libci-actions--compact", style: "flex-wrap: wrap" },
        roles.map(r => h(EnumDisplay, { options: ENUMS.projectRole, value: r, size: "small" })),
      );
    },
  },
  {
    title: t("base.props.joinedAt"),
    key: "createdAt",
    width: 160,
    render: row => h(RelativeTime, { value: row.createdAt }),
  },
  {
    title: t("base.props.ops"),
    key: "ops",
    width: 100,
    minWidth: 100,
    fixed: "right",
    render: row => {
      const ops: ReturnType<typeof h>[] = [
        h(ActionButton, {
          icon: IconLucidePencil,
          tone: "indigo",
          size: "small",
          accessDecision: () => canManageMembers.value,
          ariaLabel: t("base.action.edit.label"),
          tooltip: t("base.action.edit.label"),
          onClick: () => openEdit(row),
        }),
        h(ActionButton, {
          icon: IconLucideTrash2,
          tone: "danger",
          size: "small",
          accessDecision: () => canManageMembers.value,
          ariaLabel: t("base.action.remove.label"),
          tooltip: t("base.action.remove.label"),
          confirm: true,
          confirmTitle: t("entity.projectMember.action.remove.confirm", { account: fmtAccount(row) }),
          action: () => handleRemove(row),
        }),
      ];
      return h("div", { class: "libci-actions libci-actions--compact" }, ops);
    },
  },
]);
</script>

<template>
  <section v-if="projectId" class="libci-page libci-members">
    <PageHeader :desc="t('feat.projectMembers.desc')" :title="t('feat.nav.members')" />

    <MemberInviteDrawer v-model:show="showInvite" :project-id="projectId" @invited="onInvited" />

    <MemberEditDrawer v-model:show="showEdit" :member="currentEdit" @saved="onEdited" />

    <div class="libci-panel libci-panel--table">
      <LcTableToolbar :source="table">
        <LcTableToolbarFilter name="roles">
          <EnumSelect
            v-model="filters.roles"
            :options="ENUMS.projectRole"
            :placeholder="t('entity.projectMember.filters.roles.placeholder')"
            multiple
            style="width: var(--control-sm)"
          />
        </LcTableToolbarFilter>
        <template #actions>
          <ActionButton
            :access-decision="() => canManageMembers"
            :icon="IconLucidePlus"
            size="medium"
            tone="brand"
            @click="showInvite = true"
          >
            {{ t("entity.projectMember.action.invite.label") }}
          </ActionButton>
        </template>
      </LcTableToolbar>

      <LcTableView :columns="columns" :source="table">
        <template #empty>
          <span v-if="table.active.value">{{ t("feat.projectMembers.empty.noMatch") }}</span>
          <span v-else>{{ t("feat.projectMembers.empty.none") }}</span>
        </template>
      </LcTableView>
    </div>
  </section>
</template>
