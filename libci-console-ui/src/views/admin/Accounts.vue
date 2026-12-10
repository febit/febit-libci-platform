<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { missingContextError } from "@/shared/http/error";
import type { DataTableColumns } from "naive-ui";
import type { AccountStatus, AccountVO } from "@/api/schema";
import type { ActionHandler } from "@/shared/contract";
import IconLucideBan from "~icons/lucide/ban";
import IconLucideCircleCheck from "~icons/lucide/circle-check";
import IconLucideKeyRound from "~icons/lucide/key-round";
import IconLucidePencil from "~icons/lucide/pencil";
import IconLucideShieldCheck from "~icons/lucide/shield-check";
import IconLucideShieldOff from "~icons/lucide/shield-off";
import IconLucideTrash2 from "~icons/lucide/trash2";
import IconLucideUserPlus from "~icons/lucide/user-plus";
import IconLucideUserX from "~icons/lucide/user-x";
import { AdminAccountsApi } from "@/api";
import { AdminScope } from "@/domain/admin-scopes";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { useOffsetTableSource } from "@/shared/table/source";
import { queryEnumValue, queryString } from "@/shared/table/urlSync";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { useRowSelection } from "@/shared/composables/useRowSelection";
import { ENUMS } from "@/components/meta/enums";
import { MAX_ACCOUNT_NAME_LENGTH } from "@/validation/core";
import AdminAccountDrawer from "@/views/admin/components/AdminAccountDrawer.vue";
import AdminAccountResetModal from "@/views/admin/components/AdminAccountResetModal.vue";
import AdminGrantPermissionsDrawer from "@/views/admin/components/AdminGrantPermissionsDrawer.vue";

const { t } = useI18n();

usePageTitle(() => t("feat.accountList.title"));

const { message } = useFeedback();

interface AccountFilter {
  q: string;
  status: AccountStatus | null;
}

const accountTable = useOffsetTableSource<AccountVO, AccountFilter>({
  rowKey: "id",
  filters: { q: "", status: null },
  initialSort: ["id"],
  url: {
    nav: true,
    read: query => {
      const out: Partial<AccountFilter> = {};
      const q = queryString(query.q);
      const status = queryEnumValue(query.status, ENUMS.accountStatus);
      if (q) {
        out.q = q;
      }
      if (status) {
        out.status = status;
      }
      return out;
    },
    write: filter => ({
      q: filter.q || undefined,
      status: filter.status ?? undefined,
    }),
  },
  fetch: ({ page, filter }) =>
    AdminAccountsApi.search({
      page,
      body: {
        q: filter.q || undefined,
        status: filter.status ?? undefined,
      },
    }),
});

const showAccount = ref(false);
const accountTarget = ref<AccountVO | null>(null);

function openCreate() {
  accountTarget.value = null;
  showAccount.value = true;
}

function openEdit(row: AccountVO) {
  accountTarget.value = row;
  showAccount.value = true;
}

const showReset = ref(false);
const resetTarget = ref<AccountVO | null>(null);

function openReset(row: AccountVO) {
  resetTarget.value = row;
  showReset.value = true;
}

const deleteMutation = useMutation<AccountVO, void>(
  row => {
    if (row.id == null) {
      throw missingContextError("account delete: missing account id");
    }
    return AdminAccountsApi.remove({ id: row.id });
  },
  {
    onSuccess: () => {
      void accountTable.reload();
      message({ kind: "success", message: t("entity.account.feedback.deleted.title") });
    },
  },
);

function handleDelete(row: AccountVO): ActionHandler {
  return async () => {
    const result = await deleteMutation.run(row);
    return result.ok;
  };
}

const { selected: selectedIds, checkedKeys, onCheckedKeys, clear: clearSelection } = useRowSelection();
const batchDeleteMutation = useMutation<number[], void>(ids => AdminAccountsApi.batchRemove({ ids }), {
  onSuccess: (_, removed) => {
    clearSelection();
    void accountTable.reload();
    message({ kind: "success", message: t("entity.account.feedback.batchDeleted.title", { count: removed.length }) });
  },
});

function handleBatchDelete(): ActionHandler {
  const ids = [...selectedIds.value];
  return async () => {
    if (!ids.length) {
      return false;
    }
    const result = await batchDeleteMutation.run(ids);
    return result.ok;
  };
}

const enableMutation = useMutation<AccountVO, void>(
  row => {
    if (row.id == null) {
      throw missingContextError("account enable: missing account id");
    }
    return AdminAccountsApi.enable({ id: row.id });
  },
  {
    onSuccess: () => {
      void accountTable.reload();
      message({ kind: "success", message: t("entity.account.feedback.enabled.title") });
    },
  },
);
const disableMutation = useMutation<AccountVO, void>(
  row => {
    if (row.id == null) {
      throw missingContextError("account disable: missing account id");
    }
    return AdminAccountsApi.block({ id: row.id });
  },
  {
    onSuccess: () => {
      void accountTable.reload();
      message({ kind: "success", message: t("entity.account.feedback.disabled.title") });
    },
  },
);
const deactivateMutation = useMutation<AccountVO, void>(
  row => {
    if (row.id == null) {
      throw missingContextError("account deactivate: missing account id");
    }
    return AdminAccountsApi.deactivate({ id: row.id });
  },
  {
    onSuccess: () => {
      void accountTable.reload();
      message({ kind: "success", message: t("entity.account.feedback.deactivated.title") });
    },
  },
);

function handleEnable(row: AccountVO): ActionHandler {
  return async () => {
    const result = await enableMutation.run(row);
    return result.ok;
  };
}

function handleDisable(row: AccountVO): ActionHandler {
  return async () => {
    const result = await disableMutation.run(row);
    return result.ok;
  };
}

function handleDeactivate(row: AccountVO): ActionHandler {
  return async () => {
    const result = await deactivateMutation.run(row);
    return result.ok;
  };
}

const resetMfaMutation = useMutation<AccountVO, void>(
  row => {
    if (row.id == null) {
      throw missingContextError("account reset mfa: missing account id");
    }
    return AdminAccountsApi.resetMfa({ id: row.id });
  },
  {
    onSuccess: () => {
      void accountTable.reload();
      message({ kind: "success", message: t("entity.account.feedback.mfaReset.title") });
    },
  },
);

function handleResetMfa(row: AccountVO): ActionHandler {
  return async () => {
    const result = await resetMfaMutation.run(row);
    return result.ok;
  };
}

function statusActions(row: AccountVO) {
  if (row.status !== "ACTIVE") {
    return h(ActionButton, {
      icon: IconLucideCircleCheck,
      tone: "brand",
      confirm: true,
      confirmTitle: t("entity.account.action.enable.confirm", { username: row.username }),
      ariaLabel: t("entity.account.action.enable.label"),
      tooltip: t("entity.account.action.enable.label"),
      action: handleEnable(row),
    });
  }
  return [
    h(ActionButton, {
      icon: IconLucideBan,
      tone: "warning",
      confirm: true,
      confirmTitle: t("entity.account.action.disable.confirm", { username: row.username }),
      ariaLabel: t("entity.account.action.disable.label"),
      tooltip: t("entity.account.action.disable.label"),
      action: handleDisable(row),
    }),
    h(ActionButton, {
      icon: IconLucideUserX,
      tone: "danger",
      confirm: true,
      confirmTitle: t("entity.account.action.deactivate.confirm", { username: row.username }),
      ariaLabel: t("entity.account.action.deactivate.label"),
      tooltip: t("entity.account.action.deactivate.label"),
      action: handleDeactivate(row),
    }),
  ];
}

const showGrant = ref(false);
const grantTarget = ref<AccountVO | null>(null);

function openGrant(row: AccountVO) {
  grantTarget.value = row;
  showGrant.value = true;
}

const columns = computed<DataTableColumns<AccountVO>>(() => [
  { type: "selection", width: 48, minWidth: 48, fixed: "left" },
  {
    title: t("base.props.id"),
    key: "id",
    width: 90,
    minWidth: 90,
    sorter: true,
    render: row => h(CopyableText, { value: String(row.id), mono: true }),
  },
  {
    title: t("base.props.username"),
    key: "username",
    width: 160,
    minWidth: 160,
    render: row => h(CopyableText, { value: row.username }),
  },
  {
    title: t("base.props.displayName"),
    key: "displayName",
    width: 160,
    minWidth: 160,
    render: row => row.displayName ?? "—",
  },
  {
    title: t("base.props.status"),
    key: "status",
    width: 100,
    minWidth: 100,
    render: row => h(EnumDisplay, { options: ENUMS.accountStatus, value: row.status, size: "small" }),
  },
  {
    title: t("base.props.type"),
    key: "kind",
    width: 90,
    minWidth: 90,
    render: row => h(EnumDisplay, { options: ENUMS.accountKind, value: row.kind, size: "small" }),
  },
  {
    title: t("base.props.mfaEnabled"),
    key: "mfaEnabled",
    width: 90,
    minWidth: 90,
    render: row => h(EnumDisplay, { options: ENUMS.mfaEnabled, value: row.mfaEnabled ? "T" : "F", size: "small" }),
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
    title: t("base.props.lastActiveAt"),
    key: "lastActiveAt",
    width: 140,
    minWidth: 140,
    render: row => (row.lastActiveAt ? h(RelativeTime, { value: row.lastActiveAt }) : "—"),
  },
  {
    title: t("base.props.ops"),
    key: "ops",
    width: 380,
    minWidth: 380,
    fixed: "right",
    render: row =>
      h("div", { class: "libci-actions libci-actions--compact" }, [
        statusActions(row),
        h(ActionButton, {
          tone: "warning",
          icon: IconLucideKeyRound,
          ariaLabel: t("entity.account.action.resetPassword.label"),
          tooltip: t("entity.account.action.resetPassword.label"),
          onClick: () => openReset(row),
        }),
        ...(row.mfaEnabled
          ? [
              h(ActionButton, {
                icon: IconLucideShieldOff,
                tone: "warning",
                confirm: true,
                confirmTitle: t("entity.account.action.resetMfa.confirm", { username: row.username }),
                ariaLabel: t("entity.account.action.resetMfa.label"),
                tooltip: t("entity.account.action.resetMfa.label"),
                action: handleResetMfa(row),
              }),
            ]
          : []),
        h(ActionButton, {
          icon: IconLucideShieldCheck,
          tone: "brand",
          ariaLabel: t("entity.account.action.grant.label"),
          tooltip: t("entity.account.action.grant.label"),
          onClick: () => openGrant(row),
        }),
        h(ActionButton, {
          tone: "indigo",
          icon: IconLucidePencil,
          ariaLabel: t("base.action.edit.label"),
          tooltip: t("base.action.edit.label"),
          onClick: () => openEdit(row),
        }),
        h(ActionButton, {
          can: AdminScope.PlatformAdminOnly,
          icon: IconLucideTrash2,
          tone: "danger",
          confirm: true,
          confirmTitle: t("entity.account.action.delete.confirm", { username: row.username }),
          ariaLabel: t("base.action.delete.label"),
          tooltip: t("base.action.delete.label"),
          action: handleDelete(row),
        }),
      ]),
  },
]);
</script>

<template>
  <section class="libci-page admin-account">
    <PageHeader :desc="t('feat.account.desc')" :title="t('feat.accountList.title')" />

    <div class="libci-panel libci-panel--table">
      <LcTableToolbar :source="accountTable" name="account">
        <LcTableToolbarFilter name="q">
          <KeywordsSearch v-model="accountTable.filters.q" :maxlength="MAX_ACCOUNT_NAME_LENGTH" />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="status">
          <EnumSelect
            v-model="accountTable.filters.status"
            :options="ENUMS.accountStatus"
            :placeholder="t('feat.account.filters.status.placeholder')"
            style="width: var(--control-sm)"
          />
        </LcTableToolbarFilter>

        <template #actions>
          <ActionButton
            v-if="selectedIds.size"
            :action="handleBatchDelete()"
            :can="AdminScope.PlatformAdminOnly"
            :confirm-title="t('entity.account.action.batchDelete.confirm')"
            :icon="IconLucideTrash2"
            :label="t('entity.account.action.batchDelete.label', { count: selectedIds.size })"
            confirm
            tone="danger"
          />
          <ActionButton :icon="IconLucideUserPlus" tone="brand" @click="openCreate">
            {{ t("entity.account.action.create.label") }}
          </ActionButton>
        </template>
      </LcTableToolbar>

      <LcTableView
        :checked-row-keys="checkedKeys"
        :columns="columns"
        :source="accountTable"
        @update:checked-row-keys="onCheckedKeys"
      >
        <template #empty>
          <span v-if="accountTable.active.value">{{ t("feat.account.empty.noMatch") }}</span>
          <span v-else>{{ t("feat.account.empty.none") }}</span>
        </template>
      </LcTableView>
    </div>

    <AdminAccountDrawer v-model:show="showAccount" :account="accountTarget" @saved="accountTable.reload()" />

    <AdminAccountResetModal
      v-model:show="showReset"
      :account-id="resetTarget?.id ?? null"
      :username="resetTarget?.username ?? ''"
      @reset="accountTable.reload()"
    />

    <AdminGrantPermissionsDrawer
      v-model:show="showGrant"
      :account-display-name="grantTarget?.username"
      :account-id="grantTarget?.id ?? null"
    />
  </section>
</template>
