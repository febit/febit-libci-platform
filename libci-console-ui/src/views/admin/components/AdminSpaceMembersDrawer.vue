<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DataTableColumns } from "naive-ui";
import { NModal } from "naive-ui";
import type {
  ProjectSpaceMemberFilter,
  ProjectSpaceMemberPatchForm,
  ProjectSpaceMemberVO,
  ProjectSpaceRole,
} from "@/api/schema";
import type { ActionHandler, Page } from "@/shared/contract";
import { useI18n } from "vue-i18n";
import IconLucideTrash2 from "~icons/lucide/trash2";
import IconLucideUserPlus from "~icons/lucide/user-plus";
import IconLucideUserX from "~icons/lucide/user-x";
import { ProjectSpaceMembersApi } from "@/api";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFormAction } from "@/shared/form/useFormAction";
import { useMutation } from "@/shared/composables/useMutation";
import { useOffsetTableSource } from "@/shared/table/source";
import { useRowSelection } from "@/shared/composables/useRowSelection";
import { ENUMS } from "@/components/meta/enums";
import { missingContextError } from "@/shared/http/error";
import { fromPromise } from "@/shared/source";
import { toIdList } from "@/shared/utils/ids";
import { useAccountBriefStore } from "@/stores/accountBrief";
import { requiredArray, requiredValue } from "@/validation";

defineOptions({ name: "AdminSpaceMembersDrawer" });

const props = defineProps<{ spaceId: number; spaceName: string }>();
const { t } = useI18n();
const feedback = useFeedback();

const accountBriefs = useAccountBriefStore();

const show = defineModel<boolean>("show", { required: true });
const title = computed(() => t("feat.member.title", { name: props.spaceName || "—" }));

const memberTable = useOffsetTableSource<ProjectSpaceMemberVO, ProjectSpaceMemberFilter>({
  rowKey: "id",
  filters: { q: "", roles: [] },
  initialSize: 10,
  fetch: ({ page, filter }) => {
    if (props.spaceId == null) {
      return fromPromise<Page<ProjectSpaceMemberVO>>(
        Promise.resolve({ rows: [], meta: { page: 1, size: 10, total: 0 } }),
      );
    }
    return ProjectSpaceMembersApi.search({ spaceId: props.spaceId, page, body: filter }).tap(p => {
      void accountBriefs.ensure(
        p.rows
          .filter((r): r is ProjectSpaceMemberVO & { accountId: number } => r.accountId != null)
          .map(r => r.accountId),
      );
    });
  },
});
const { filters: memberFilters } = memberTable;

watch(show, v => {
  if (v) {
    void memberTable.reload();
    selectedMemberIds.value = new Set();
  }
});

// The drawer stays mounted when another space is opened: reload for the new target, not just on open.
watch(
  () => props.spaceId,
  () => {
    if (!show.value) {
      return;
    }
    void memberTable.reload();
    selectedMemberIds.value = new Set();
  },
);

function toSingleRole(value: unknown): ProjectSpaceRole {
  const role = Array.isArray(value) ? value[0] : value;
  return (role as ProjectSpaceRole | null) ?? "USER";
}

function handleChangeRole(row: ProjectSpaceMemberVO, role: ProjectSpaceRole) {
  const rowId = row.id;
  const accountId = row.accountId;
  if (rowId == null || accountId == null || pendingRoleIds.value.has(rowId)) {
    return;
  }
  const next = new Set(pendingRoleIds.value);
  next.add(rowId);
  pendingRoleIds.value = next;
  void roleUpdateMutation.run({ spaceId: props.spaceId, accountId, role }).finally(() => {
    const settled = new Set(pendingRoleIds.value);
    settled.delete(rowId);
    pendingRoleIds.value = settled;
  });
}

const memberColumns = computed<DataTableColumns<ProjectSpaceMemberVO>>(() => [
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
    key: "role",
    width: 180,
    minWidth: 180,
    render: row =>
      h(EnumSelect, {
        "modelValue": row.role,
        "options": ENUMS.projectSpaceRole,
        "disabled": row.id != null && pendingRoleIds.value.has(row.id),
        "style": "width: 100%",
        "onUpdate:modelValue": (value: unknown) => handleChangeRole(row, toSingleRole(value)),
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
const addForm = useFormModel<ProjectSpaceMemberPatchForm>({
  defaultValues: () => ({ accountIds: [], role: "USER" }),
  schema: {
    accountIds: [requiredArray("base.props.account")],
    role: [requiredValue("base.props.role")],
  },
});
provide(LC_FORM_MODEL_KEY, addForm);
const addAction = useFormAction<
  ProjectSpaceMemberPatchForm,
  { spaceId: number; body: ProjectSpaceMemberPatchForm },
  ProjectSpaceMemberVO[]
>(addForm, {
  build: form => ({ spaceId: props.spaceId, body: form }),
  submit: async ({ spaceId, body }): Promise<ProjectSpaceMemberVO[]> =>
    ProjectSpaceMembersApi.patchMembers({ spaceId, body }),
  onSuccess: () => {
    showAddMember.value = false;
    addAction.reset();
    feedback.message({ kind: "success", message: t("feat.member.feedback.added.title") });
    void memberTable.reload();
  },
});
const addError = addAction.error;

function onSelectAccounts(value: number | number[] | null) {
  addForm.value.accountIds = toIdList(value);
}

function openAddMember() {
  addAction.reset();
  showAddMember.value = true;
}

const pendingRoleIds = ref<Set<number>>(new Set());
// The id is captured into the mutation payload at click time: queued writes must not read live props,
// or a switch to another space while a write is pending sends the old write to the new space.
const roleUpdateMutation = useMutation<
  { spaceId: number; accountId: number; role: ProjectSpaceRole },
  ProjectSpaceMemberVO
>(async v => ProjectSpaceMembersApi.update({ spaceId: v.spaceId, accountId: v.accountId, body: { role: v.role } }), {
  onSuccess: () => {
    feedback.message({ kind: "success", message: t("feat.member.feedback.roleUpdated.title") });
    void memberTable.reload();
  },
});

const removeMemberMutation = useMutation<{ spaceId: number; row: ProjectSpaceMemberVO }, void>(
  ({ spaceId, row }) => {
    if (row.accountId == null) {
      throw missingContextError("space member remove: missing accountId");
    }
    return ProjectSpaceMembersApi.remove({ spaceId, accountId: row.accountId });
  },
  {
    onSuccess: () => {
      feedback.message({ kind: "success", message: t("feat.member.feedback.removed.title") });
      void memberTable.reload();
    },
  },
);

function handleRemoveMember(row: ProjectSpaceMemberVO): ActionHandler {
  return async () => {
    const result = await removeMemberMutation.run({ spaceId: props.spaceId, row });
    return result.ok;
  };
}

const {
  selected: selectedMemberIds,
  checkedKeys: checkedMemberKeys,
  onCheckedKeys: onCheckedMemberKeys,
  clear: clearSelection,
} = useRowSelection();
const batchRemoveMutation = useMutation<{ spaceId: number; ids: number[] }, void>(
  ({ spaceId, ids }) => ProjectSpaceMembersApi.batchRemove({ spaceId, ids }),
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
    const result = await batchRemoveMutation.run({ spaceId: props.spaceId, ids });
    return result.ok;
  };
}
</script>

<template>
  <LcFormDrawer v-model:show="show" :title="title" :width="560">
    <div class="libci-member-tab">
      <LcTableToolbar :source="memberTable">
        <LcTableToolbarFilter name="q">
          <KeywordsSearch v-model="memberFilters.q" />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="roles">
          <EnumSelect
            :model-value="memberFilters.roles"
            :options="ENUMS.projectSpaceRole"
            :placeholder="t('feat.member.filters.roles.placeholder')"
            multiple
            style="width: var(--control-md)"
            @update:model-value="(v: unknown) => (memberFilters.roles = v as ProjectSpaceRole[])"
          />
        </LcTableToolbarFilter>
        <template #actions>
          <ActionButton :icon="IconLucideUserPlus" tone="brand" @click="openAddMember">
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
          <span v-if="memberFilters.q || memberFilters.roles?.length">{{ t("feat.member.empty.noMatch") }}</span>
          <span v-else>{{ t("feat.spaceMembers.empty.none") }}</span>
        </template>
      </LcTableView>
    </div>

    <NModal
      v-model:show="showAddMember"
      :title="t('feat.member.action.add.title')"
      preset="card"
      style="width: var(--content-card)"
    >
      <NForm class="libci-form-sections" label-placement="top" @submit.prevent="addAction.submit">
        <section class="libci-form-section">
          <LcFormItem :label="t('base.props.account')" path="accountIds">
            <UserSelect
              :clearable="true"
              :model-value="addForm.accountIds"
              mode="admin"
              multiple
              @update:model-value="onSelectAccounts"
            />
          </LcFormItem>
          <LcFormItem :label="t('base.props.role')" path="role">
            <EnumSelect
              :model-value="addForm.role"
              :options="ENUMS.projectSpaceRole"
              style="width: 100%"
              @update:model-value="(v: unknown) => (addForm.role = v as ProjectSpaceRole)"
            />
          </LcFormItem>
          <LcFormErrorTip v-if="addError" :error="addError" />
          <div class="libci-form__actions">
            <ActionButton :action="addAction.submit" :icon="IconLucideUserPlus" size="medium" tone="brand">
              {{ t("base.action.add.label") }}
            </ActionButton>
          </div>
        </section>
      </NForm>
    </NModal>
  </LcFormDrawer>
</template>
