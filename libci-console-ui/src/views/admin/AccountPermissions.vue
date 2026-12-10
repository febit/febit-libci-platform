<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { missingContextError } from "@/shared/http/error";
import type { DataTableColumns } from "naive-ui";
import { NSelect } from "naive-ui";
import type { AccountPermissionFilter, AccountPermissionVO } from "@/api/schema";

import type { ActionHandler } from "@/shared/contract";
import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import IconLucideShieldCheck from "~icons/lucide/shield-check";
import IconLucideTrash2 from "~icons/lucide/trash2";
import IconLucideUserX from "~icons/lucide/user-x";
import ActorTag from "@/components/business/ActorTag.vue";
import { AdminAccountPermissionsApi, AdminPermissionsApi } from "@/api";
import { numericId } from "@/shared/http/dsl";
import { fromPromise } from "@/shared/source";

import { useFeedback } from "@/shared/composables/useFeedback";
import { useFetch } from "@/shared/composables/useFetch";
import { useMutation } from "@/shared/composables/useMutation";
import { useOffsetTableSource } from "@/shared/table/source";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import SelectEmpty from "@/shared/components/ui/SelectEmpty.vue";
import { mergeRowSelection } from "@/shared/utils/rowSelection";
import { logger } from "@/shared/utils/logger";
import AdminGrantPermissionsDrawer from "@/views/admin/components/AdminGrantPermissionsDrawer.vue";

const { t } = useI18n();

const codesFetch = useFetch<string[]>(() => fromPromise(AdminPermissionsApi.list()), { immediate: true });
const allCodes = computed(() => codesFetch.lastData.value ?? []);
const codesLoading = computed(() => codesFetch.loading.value);

usePageTitle(() => t("feat.permission.title"));

const { message } = useFeedback();

const route = useRoute();
type PermFilter = Omit<AccountPermissionFilter, "accountId"> & { accountId?: number | null };
const rowsSnapshot = ref<AccountPermissionVO[]>([]);
const permTable = useOffsetTableSource<AccountPermissionVO, PermFilter>({
  rowKey: "id",
  filters: { accountId: undefined, code: undefined },
  initialSort: ["id"],
  fetch: ({ page, filter }) =>
    AdminAccountPermissionsApi.search({
      page,
      body: { ...filter, accountId: filter.accountId ?? undefined, code: filter.code || undefined },
    }),
  onLoaded: page => {
    rowsSnapshot.value = page.rows;
  },
});
watch(
  () => route.query.accountId,
  v => {
    const id = numericId(v);
    permTable.filters.accountId = id > 0 ? id : undefined;
  },
  { immediate: true },
);

const showGrant = ref(false);
const codeOptions = computed(() => allCodes.value.map(c => ({ label: c, value: c })));

function onGranted() {
  void permTable.reload();
}

const removeMutation = useMutation<{ accountId: number; code: string }, void>(
  target => AdminAccountPermissionsApi.remove({ accountId: target.accountId, body: { permissions: [target.code] } }),
  {
    onSuccess: () => {
      void permTable.reload();
      message({ kind: "success", message: t("entity.permission.feedback.removed.title") });
    },
  },
);

function handleRemove(row: AccountPermissionVO): ActionHandler {
  return async () => {
    if (row.accountId == null || !row.code) {
      throw missingContextError("permission remove: missing accountId or code");
    }
    const result = await removeMutation.run({ accountId: row.accountId, code: row.code });
    return result.ok;
  };
}

const checkedRowKeys = ref<Array<string | number>>([]);
// Rows of previous pages are gone from `rowsSnapshot`: keep the objects so a cross-page batch removes exactly the shown count.
const selectedRows = ref<Map<string | number, AccountPermissionVO>>(new Map());

function onCheckedKeys(keys: Array<string | number>) {
  checkedRowKeys.value = keys;
  selectedRows.value = mergeRowSelection(selectedRows.value, keys, rowsSnapshot.value, row => row.id);
}

const checkedRows = computed(() => [...selectedRows.value.values()]);

const batchRemoveMutation = useMutation<
  AccountPermissionVO[],
  { removed: number; failed: number; failedAccountIds: Set<number> }
>(
  async rows => {
    const codesByAccount = new Map<number, string[]>();
    for (const row of rows) {
      if (row.accountId == null || !row.code) {
        throw missingContextError("permission batch remove: missing accountId or code");
      }
      const codes = codesByAccount.get(row.accountId) ?? [];
      codes.push(row.code);
      codesByAccount.set(row.accountId, codes);
    }
    let removed = 0;
    const failedAccountIds = new Set<number>();
    for (const [accountId, codes] of codesByAccount) {
      try {
        await AdminAccountPermissionsApi.remove({ accountId, body: { permissions: codes } });
        removed += codes.length;
      } catch (error) {
        failedAccountIds.add(accountId);
        logger.warn("permission", "Batch remove failed for account", { accountId, codes }, error);
      }
    }
    return { removed, failed: rows.length - removed, failedAccountIds };
  },
  {
    onSuccess: (result, rows) => {
      void permTable.reload();
      if (result.failed === 0) {
        checkedRowKeys.value = [];
        selectedRows.value = new Map();
        message({
          kind: "success",
          message: t("entity.permission.feedback.batchRemoved.title", { count: rows.length }),
        });
        return;
      }
      // Clear only the grants that were actually removed; keep failed ones selected for retry.
      const failedKeys = new Set<string | number>(
        rows.flatMap(r =>
          r.id != null && r.accountId != null && result.failedAccountIds.has(r.accountId) ? [r.id] : [],
        ),
      );
      checkedRowKeys.value = checkedRowKeys.value.filter(k => failedKeys.has(k));
      selectedRows.value = new Map([...selectedRows.value].filter(([key]) => failedKeys.has(key)));
      message({
        kind: "warning",
        message: t("entity.permission.feedback.batchPartiallyRemoved.title", {
          removed: result.removed,
          failed: result.failed,
        }),
      });
    },
  },
);

function handleBatchRemove(): ActionHandler {
  const rows = checkedRows.value;
  return async () => {
    if (!rows.length) {
      return false;
    }
    const result = await batchRemoveMutation.run(rows);
    return result.ok;
  };
}

const columns = computed<DataTableColumns<AccountPermissionVO>>(() => [
  { type: "selection", multiple: true, width: 48, minWidth: 48, fixed: "left" },
  {
    title: t("base.props.id"),
    key: "id",
    width: 90,
    minWidth: 90,
    sorter: true,
    render: row => h(CopyableText, { value: String(row.id), mono: true }),
  },
  {
    title: t("base.props.account"),
    key: "accountId",
    width: 150,
    minWidth: 150,
    sorter: true,
    render: row =>
      h(ActorTag, {
        id: row.accountId ?? null,
        name: row.account?.username ?? null,
        badge: false,
        kind: "account",
      }),
  },
  {
    title: t("base.props.code"),
    key: "code",
    width: 240,
    minWidth: 240,
    render: row => h(CopyableText, { value: row.code ?? "—", mono: true }),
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
          confirmTitle: t("entity.permission.action.remove.confirm", {
            username: row.account?.username ?? row.accountId,
            code: row.code,
          }),
          ariaLabel: t("base.action.remove.label"),
          tooltip: t("base.action.remove.label"),
          action: handleRemove(row),
        }),
      ]),
  },
]);
</script>

<template>
  <section class="libci-page admin-permission">
    <PageHeader :desc="t('feat.permission.desc')" :title="t('feat.permission.title')" />

    <div class="libci-panel libci-panel--table">
      <LcTableToolbar :source="permTable" name="permission">
        <LcTableToolbarFilter name="accountId">
          <UserSelect
            v-model="permTable.filters.accountId"
            :clearable="true"
            :placeholder="t('feat.permission.filters.account.placeholder')"
            mode="admin"
            style="width: var(--control-lg)"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="code">
          <NSelect
            v-model:value="permTable.filters.code"
            :options="codeOptions"
            :placeholder="t('feat.permission.filters.code.placeholder')"
            clearable
            filterable
            style="width: var(--control-md)"
          >
            <template #empty>
              <SelectEmpty
                :loading="codesLoading"
                :message="codesFetch.error.value ? t('cmp.state.loadFailed') : undefined"
              />
            </template>
          </NSelect>
        </LcTableToolbarFilter>

        <template #actions>
          <ActionButton
            v-if="codesFetch.error.value"
            :action="() => codesFetch.run()"
            :icon="IconLucideRefreshCw"
            :tooltip="t('base.action.refresh.tooltip')"
          />
          <ActionButton
            v-if="checkedRowKeys.length"
            :action="handleBatchRemove()"
            :confirm-title="t('feat.permission.action.batchRemove.confirm')"
            :icon="IconLucideTrash2"
            :label="t('entity.permission.action.batchRemove.label', { count: checkedRowKeys.length })"
            confirm
            tone="danger"
          />
          <ActionButton :icon="IconLucideShieldCheck" tone="upgrade" @click="showGrant = true">
            {{ t("base.action.grant.label") }}
          </ActionButton>
        </template>
      </LcTableToolbar>

      <LcTableView
        :checked-row-keys="checkedRowKeys"
        :columns="columns"
        :source="permTable"
        @update:checked-row-keys="onCheckedKeys"
      >
        <template #empty>
          <span v-if="permTable.active.value">{{ t("feat.permission.empty.noMatch") }}</span>
          <span v-else>{{ t("feat.permission.empty.none") }}</span>
        </template>
      </LcTableView>
    </div>

    <AdminGrantPermissionsDrawer v-model:show="showGrant" @granted="onGranted" />
  </section>
</template>
