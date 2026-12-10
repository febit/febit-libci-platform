<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DataTableColumns } from "naive-ui";
import type { ProjectMemberFilter, ProjectMemberVO, ProjectRole } from "@/api/schema";
import type { ActionHandler, Page } from "@/shared/contract";
import { missingContextError } from "@/shared/http/error";
import { useI18n } from "vue-i18n";
import IconLucideTrash2 from "~icons/lucide/trash2";
import IconLucideUserPlus from "~icons/lucide/user-plus";
import IconLucideUserX from "~icons/lucide/user-x";
import { ProjectMembersApi } from "@/api";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { useOffsetTableSource } from "@/shared/table/source";
import { useRowSelection } from "@/shared/composables/useRowSelection";
import { ENUMS } from "@/components/meta/enums";
import { fromPromise } from "@/shared/source";
import { useAccountBriefStore } from "@/stores/accountBrief";

defineOptions({ name: "AdminProjectMembersDrawer" });

const props = defineProps<{ projectId: number; projectName: string }>();
const { t } = useI18n();
const feedback = useFeedback();

const accountBriefs = useAccountBriefStore();

const show = defineModel<boolean>("show", { required: true });
const title = computed(() => t("feat.member.title", { name: props.projectName || "—" }));

const memberTable = useOffsetTableSource<ProjectMemberVO, ProjectMemberFilter>({
  rowKey: "id",
  filters: { roles: [] },
  initialSize: 10,
  fetch: ({ page, filter }) => {
    if (props.projectId == null) {
      return fromPromise<Page<ProjectMemberVO>>(Promise.resolve({ rows: [], meta: { page: 1, size: 10, total: 0 } }));
    }
    return ProjectMembersApi.search({ projectId: props.projectId, page, body: filter }).tap(p => {
      void accountBriefs.ensure(p.rows.map(r => r.accountId).filter((id): id is number => id != null));
    });
  },
});

watch(show, v => {
  if (v) {
    void memberTable.reload();
    selectedMemberIds.value = new Set();
  }
});

// The drawer stays mounted when the parent switches target: reload for the new project, not just on open.
watch(
  () => props.projectId,
  () => {
    if (!show.value) {
      return;
    }
    void memberTable.reload();
    selectedMemberIds.value = new Set();
  },
);

function handleChangeRole(row: ProjectMemberVO, roles: ProjectRole[]) {
  const rowId = row.id;
  const accountId = row.accountId;
  if (rowId == null || accountId == null || pendingRoleIds.value.has(rowId)) {
    return;
  }
  const next = new Set(pendingRoleIds.value);
  next.add(rowId);
  pendingRoleIds.value = next;
  void roleUpdateMutation.run({ projectId: props.projectId, accountId, roles }).finally(() => {
    const s = new Set(pendingRoleIds.value);
    s.delete(rowId);
    pendingRoleIds.value = s;
  });
}

const memberColumns = computed<DataTableColumns<ProjectMemberVO>>(() => [
  { type: "selection", width: 48, minWidth: 48, fixed: "left" },
  {
    title: t("base.props.account"),
    key: "accountId",
    width: 150,
    minWidth: 150,
    render: row => h(ActorTag, { id: row.accountId ?? null, badge: false, kind: "account", size: 24 }),
  },
  {
    title: t("base.props.role"),
    key: "roles",
    width: 200,
    minWidth: 200,
    render: row =>
      h(EnumSelect, {
        "modelValue": row.roles ?? [],
        "options": ENUMS.projectRole,
        "multiple": true,
        "disabled": row.id != null && pendingRoleIds.value.has(row.id),
        "style": "width: 100%",
        "onUpdate:modelValue": (v: unknown) =>
          handleChangeRole(row, ((Array.isArray(v) ? v : []) as ProjectRole[]) ?? []),
      }),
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
    width: 80,
    minWidth: 80,
    fixed: "right",
    render: row =>
      h("div", { class: "libci-actions libci-actions--compact" }, [
        h(ActionButton, {
          icon: IconLucideUserX,
          tone: "danger",
          confirm: true,
          confirmTitle: t("feat.member.action.remove.confirm", { account: row.accountId ?? "—" }),
          ariaLabel: t("base.action.remove.label"),
          tooltip: t("base.action.remove.label"),
          action: handleRemoveMember(row),
        }),
      ]),
  },
]);

const showAddMember = ref(false);

function onInvited() {
  void memberTable.reload();
}

const pendingRoleIds = ref<Set<number>>(new Set());
// Queued writes capture their target id at enqueue time; a switch while a write is pending must not
// redirect the old write to the newly selected project.
const roleUpdateMutation = useMutation<{ projectId: number; accountId: number; roles: ProjectRole[] }, ProjectMemberVO>(
  async v =>
    ProjectMembersApi.update({
      projectId: v.projectId,
      accountId: v.accountId,
      body: { roles: v.roles, exactly: true },
    }),
  {
    onSuccess: () => {
      feedback.message({ kind: "success", message: t("feat.member.feedback.roleUpdated.title") });
      void memberTable.reload();
    },
  },
);

const removeMemberMutation = useMutation<{ projectId: number; row: ProjectMemberVO }, void>(
  ({ projectId, row }) => {
    if (row.accountId == null) {
      throw missingContextError("project member remove: missing accountId");
    }
    return ProjectMembersApi.remove({ projectId, accountId: row.accountId });
  },
  {
    onSuccess: () => {
      feedback.message({ kind: "success", message: t("feat.member.feedback.removed.title") });
      void memberTable.reload();
    },
  },
);

function handleRemoveMember(row: ProjectMemberVO): ActionHandler {
  return async () => {
    const result = await removeMemberMutation.run({ projectId: props.projectId, row });
    return result.ok;
  };
}

const {
  selected: selectedMemberIds,
  checkedKeys: checkedMemberKeys,
  onCheckedKeys: onCheckedMemberKeys,
  clear: clearSelection,
} = useRowSelection();
const batchRemoveMutation = useMutation<{ projectId: number; ids: number[] }, void>(
  ({ projectId, ids }) => ProjectMembersApi.batchRemove({ projectId, ids }),
  {
    onSuccess: () => {
      clearSelection();
      feedback.message({ kind: "success", message: t("feat.member.feedback.batchRemoved.title") });
      void memberTable.reload();
    },
  },
);

function handleBatchRemove(): ActionHandler {
  const ids = [...selectedMemberIds.value];
  return async () => {
    if (!ids.length) {
      return false;
    }
    const result = await batchRemoveMutation.run({ projectId: props.projectId, ids });
    return result.ok;
  };
}
</script>

<template>
  <LcFormDrawer v-model:show="show" :title="title" :width="560">
    <div class="libci-member-tab">
      <LcTableToolbar :source="memberTable" name="member">
        <LcTableToolbarFilter name="roles">
          <EnumSelect
            :model-value="memberTable.filters.roles"
            :options="ENUMS.projectRole"
            :placeholder="t('feat.member.filters.roles.placeholder')"
            multiple
            style="width: var(--control-md)"
            @update:model-value="(v: unknown) => (memberTable.filters.roles = v as ProjectRole[])"
          />
        </LcTableToolbarFilter>
        <template #actions>
          <ActionButton :icon="IconLucideUserPlus" tone="brand" @click="showAddMember = true">
            {{ t("feat.member.action.add.label") }}
          </ActionButton>
          <ActionButton
            :action="handleBatchRemove()"
            :confirm-title="t('feat.member.action.batchRemove.confirm')"
            :disabled="selectedMemberIds.size === 0"
            :disabled-tooltip="t('feat.member.action.batchRemove.disabled.tooltip')"
            :icon="IconLucideTrash2"
            :label="t('feat.member.action.batchRemove.label')"
            confirm
            tone="danger"
          />
        </template>
      </LcTableToolbar>
      <LcTableView
        :checked-row-keys="checkedMemberKeys"
        :columns="memberColumns"
        :source="memberTable"
        @update:checked-row-keys="onCheckedMemberKeys"
      >
        <template #empty>
          <span v-if="memberTable.filters.roles?.length">{{ t("feat.member.empty.noMatch") }}</span>
          <span v-else>{{ t("feat.projectMembers.empty.none") }}</span>
        </template>
      </LcTableView>
    </div>

    <MemberInviteDrawer
      v-model:show="showAddMember"
      :default-roles="['VIEWER'] as ProjectRole[]"
      :project-id="props.projectId"
      @invited="onInvited"
    />
  </LcFormDrawer>
</template>
