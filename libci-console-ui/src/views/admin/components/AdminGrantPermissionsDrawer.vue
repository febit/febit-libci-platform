<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { TransferRenderSourceList, TreeOption } from "naive-ui";
import { NForm, NTransfer, NTree } from "naive-ui";
import type { AccountPermissionVO } from "@/api/schema";
import type { FieldHint, FieldHints } from "@/shared/form/formSchema";
import { computed, h, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideShieldCheck from "~icons/lucide/shield-check";
import { AdminAccountPermissionsApi, AdminPermissionsApi } from "@/api";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFetch } from "@/shared/composables/useFetch";
import { useFormAction } from "@/shared/form/useFormAction";
import LcFormErrorTip from "@/shared/form/LcFormErrorTip.vue";
import { fromPromise } from "@/shared/source";

const props = withDefaults(
  defineProps<{
    accountId?: number | null;
    accountDisplayName?: string;
  }>(),
  { accountId: null, accountDisplayName: undefined },
);
const emit = defineEmits<{
  (e: "granted", accountId: number): void;
}>();
const show = defineModel<boolean>("show", { required: true });
const codesFetch = useFetch<string[]>(() => AdminPermissionsApi.list(), { immediate: false });
const allCodes = computed(() => codesFetch.lastData.value ?? []);
const codesLoading = computed(() => codesFetch.loading.value);

const readonlyAccount = computed(() => props.accountId != null);
const title = computed(() =>
  readonlyAccount.value
    ? t("feat.grant.titleWith", { name: props.accountDisplayName ?? "—" })
    : t("base.action.grant.label"),
);

const { message } = useFeedback();
const { t } = useI18n();

const grantExisting = ref<string[]>([]);
const grantLoadingExisting = computed(() => existingFetch.loading.value);
// Renaming `permissions` orphans stored drafts, so featureKey must bump too.
const grantForm = useFormModel({
  defaultValues: (): { accountId: number | null; permissions: Array<string | number> } => ({
    accountId: null,
    permissions: [],
  }),
  constraints: [
    {
      id: "grant-required",
      validate: (d): FieldHints => {
        const out: Record<string, FieldHint[]> = {};
        if (d.accountId == null || !Number.isInteger(d.accountId)) {
          out.accountId = [{ severity: "error", message: t("feat.grant.selectAccount"), source: "manual" }];
        }
        // Never re-adjudicate against the permission catalog: it loads separately.
        if (!d.permissions.some(c => typeof c === "string")) {
          out.permissions = [{ severity: "error", message: t("feat.grant.selectCode"), source: "manual" }];
        }
        return out;
      },
    },
  ],
  draft: {
    featureKey: "admin-grant:v2",
    id: () => `${props.accountId ?? "new"}`,
  },
});
provide(LC_FORM_MODEL_KEY, grantForm);

const footerHint = computed(() => {
  const count = grantForm.value.permissions.filter(
    code => typeof code === "string" && !grantExisting.value.includes(code),
  ).length;
  if (!count) {
    return undefined;
  }
  return readonlyAccount.value && props.accountDisplayName
    ? t("feat.grant.hintAppendTo", { name: props.accountDisplayName, count })
    : t("feat.grant.hintAppend", { count });
});

function buildCodeTree(codes: string[]): TreeOption[] {
  interface Node {
    key: string;
    label: string;
    isLeaf: boolean;
    children: Map<string, Node>;
  }

  const ensureChild = (node: Node, key: string, make: () => Node): Node => {
    const child = node.children.get(key);
    if (child) {
      return child;
    }
    const created = make();
    node.children.set(key, created);
    return created;
  };
  const root: Node = { key: "", label: "", isLeaf: false, children: new Map() };
  for (const code of codes) {
    const parts = code.split(":");
    let node = root;
    for (let i = 0; i < parts.length; i++) {
      const key = parts.slice(0, i + 1).join(":");
      const isLeaf = i === parts.length - 1;
      node = ensureChild(node, key, () => ({
        key,
        label: isLeaf ? code : (parts[i] ?? ""),
        isLeaf,
        children: new Map(),
      }));
    }
  }
  const toItems = (n: Node): TreeOption[] =>
    [...n.children.values()].map(c => {
      if (c.isLeaf) {
        return {
          key: c.key,
          label: c.label,
        };
      }
      return {
        key: `#${c.key}`,
        label: c.label,
        children: toItems(c),
      };
    });
  return toItems(root);
}

const codeTree = computed<TreeOption[]>(() => buildCodeTree(allCodes.value));

const transferOptions = computed(() => allCodes.value.map(c => ({ label: c, value: c })));

const renderSourceList: TransferRenderSourceList = ({ onCheck, pattern }) =>
  h(NTree, {
    style: "margin: 0 4px;",
    checkable: true,
    selectable: false,
    blockLine: true,
    checkOnClick: true,
    cascade: true,
    keyField: "key",
    data: codeTree.value,
    defaultExpandAll: true,
    pattern,
    checkedKeys: grantForm.value.permissions,
    onUpdateCheckedKeys: (checkedKeys: Array<string | number>) => {
      onCheck(checkedKeys.filter(k => typeof k === "string" && !k.startsWith("#")));
    },
  });

const existingFetch = useFetch<AccountPermissionVO[]>(
  ctx => fromPromise(AdminAccountPermissionsApi.list({ body: { accountId: ctx.query } })),
  {
    immediate: false,
    errorsToCaller: true,
    onSuccess: existing => {
      const codes = existing.map(v => v.code).filter((c): c is string => !!c);
      grantExisting.value = codes;
      grantForm.value.permissions = [...codes];
    },
  },
);

function load() {
  resetGrant();
  void codesFetch.run(); // Preload the permission catalog asynchronously; failures are surfaced by the presenter
  // Load directly instead of relying on the accountId watcher: reopening the same account keeps the same id and
  // the watcher would not fire, leaving the drawer showing "no permissions".
  const id = grantForm.value.accountId;
  if (id != null && Number.isInteger(id)) {
    void existingFetch.run({ query: String(id) });
  }
}

watch(
  () => grantForm.value.accountId,
  id => {
    grantExisting.value = [];
    grantForm.value.permissions = [];
    if (id == null || !Number.isInteger(id)) {
      return;
    }
    void existingFetch.run({ query: String(id) });
  },
);

function resetGrant() {
  // Reset is load: values and baseline must update together.
  grantForm.reset({ accountId: readonlyAccount.value ? props.accountId : null, permissions: [] });
  grantExisting.value = [];
}

const action = useFormAction(grantForm, {
  submit: (v: { accountId: number; permissions: string[] }) =>
    AdminAccountPermissionsApi.add({ accountId: v.accountId, body: { permissions: v.permissions } }),
  // No :error binding: errors surface through the global toast.
  errorsToCaller: false,
  // Submit what the user sees: do not filter against the catalog.
  build: (d): { accountId: number; permissions: string[] } => ({
    accountId: d.accountId ?? 0,
    permissions: d.permissions.filter((c): c is string => typeof c === "string"),
  }),
  onSuccess: (_data, vars) => {
    show.value = false;
    emit("granted", vars.accountId);
    resetGrant();
    message({ kind: "success", message: t("feat.grant.success") });
  },
});
const hosts = { grantForm };
</script>

<template>
  <LcFormDrawer
    v-model:show="show"
    :form="hosts.grantForm"
    :hint="footerHint"
    :load="load"
    :native-scrollbar="false"
    :title="title"
    :width="560"
  >
    <NForm class="libci-form-sections" label-placement="top">
      <section class="libci-form-section">
        <LcFormItem :label="t('base.props.account')" path="accountId">
          <UserSelect v-if="!readonlyAccount" v-model="grantForm.accountId" :clearable="true" mode="admin" />
          <UserSelect v-else :model-value="grantForm.accountId" :readonly="true" mode="admin" />
        </LcFormItem>
        <LcFormItem :label="t('base.props.code')" flex path="permissions">
          <p v-if="grantLoadingExisting" class="libci-text-note">
            {{ t("feat.grant.loadingExisting") }}
          </p>
          <LcFormErrorTip v-else-if="existingFetch.error.value" :error="existingFetch.error.value" />
          <p v-else-if="grantExisting.length" class="libci-text-note">
            {{ t("feat.grant.existingHint", { count: grantExisting.length }) }}
          </p>
          <!-- `NTransfer` has no `loading` prop, so the catalog preload is expressed as "not operable yet". -->
          <NTransfer
            v-model:value="grantForm.permissions"
            :disabled="codesLoading"
            :options="transferOptions"
            :render-source-list="renderSourceList"
            source-filterable
            style="width: 100%; height: 360px"
          />
        </LcFormItem>
      </section>
    </NForm>
    <template #footer>
      <ActionButton :action="action.submit" :icon="IconLucideShieldCheck" size="medium" tone="upgrade">
        {{ t("base.action.grant.label") }}
      </ActionButton>
    </template>
  </LcFormDrawer>
</template>
