<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { IssuedCredentialAdminVO, IssuedCredentialScope } from "@/api/schema";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import type { DataTableColumns } from "naive-ui";
import { NButton, NDataTable, NDatePicker, NInput, NModal } from "naive-ui";
import { AdminIssuedCredentialsApi } from "@/api";
import { ENUMS } from "@/components/meta/enums";
import { useFetch } from "@/shared/composables/useFetch";
import { fromPromise } from "@/shared/source";
import { formatExactTime } from "@/shared/utils/time";
import { credentialStatusOf, renderCredentialEntityCell } from "../issuedCredentialShared";

defineOptions({ name: "AdminIssuedCredentialQueryModal" });

const props = defineProps<{ mode: "byScope" | "expiring" }>();
const show = defineModel<boolean>("show", { required: true });
const { t } = useI18n();

const scopeType = ref<IssuedCredentialScope | null>(null);
const scopeId = ref("");
const before = ref<number | null>(null);
const rows = ref<IssuedCredentialAdminVO[]>([]);
const searched = ref(false);

const canSubmit = computed(() =>
  props.mode === "byScope" ? scopeType.value != null && !!scopeId.value : before.value != null,
);

const query = useFetch<IssuedCredentialAdminVO[]>(
  () => {
    if (props.mode === "byScope") {
      const type = scopeType.value;
      const id = scopeId.value;
      if (!type || !id) {
        throw new Error("By-scope query requires a scope type and id");
      }
      return fromPromise(AdminIssuedCredentialsApi.byScope({ scopeType: type, scopeId: id }));
    }
    const cutoff = before.value;
    if (cutoff == null) {
      throw new Error("Expiring query requires a cutoff time");
    }
    return fromPromise(AdminIssuedCredentialsApi.expiring({ before: new Date(cutoff).toISOString() }));
  },
  { immediate: false, errorsToCaller: true },
);
const { loading } = query;

async function submit() {
  if (!canSubmit.value || loading.value) {
    return;
  }
  const data = await query.run();
  if (data === undefined) {
    return;
  }
  searched.value = true;
  rows.value = data;
}

function reset() {
  scopeType.value = null;
  scopeId.value = "";
  before.value = null;
  rows.value = [];
  searched.value = false;
}

const title = computed(() =>
  props.mode === "byScope"
    ? t("feat.issuedCredential.query.byScope.title")
    : t("feat.issuedCredential.query.expiring.title"),
);
const hint = computed(() =>
  props.mode === "byScope"
    ? t("feat.issuedCredential.query.byScope.hint")
    : t("feat.issuedCredential.query.expiring.hint"),
);

const columns = computed<DataTableColumns<IssuedCredentialAdminVO>>(() => [
  {
    title: t("feat.issuedCredential.props.name.label"),
    key: "name",
    minWidth: 160,
    render: row => row.name ?? "—",
  },
  {
    title: t("feat.issuedCredential.props.subject.label"),
    key: "subjectId",
    minWidth: 180,
    render: row => renderCredentialEntityCell(row, "subject"),
  },
  {
    title: t("feat.issuedCredential.props.scope.label"),
    key: "scopeId",
    minWidth: 160,
    render: row => renderCredentialEntityCell(row, "scope"),
  },
  {
    title: t("feat.issuedCredential.props.status.label"),
    key: "status",
    width: 85,
    render: row => {
      switch (credentialStatusOf(row)) {
        case "revoked":
          return t("feat.issuedCredential.status.revoked");
        case "expired":
          return t("feat.issuedCredential.status.expired");
        case "active":
          return t("feat.issuedCredential.status.active");
      }
    },
  },
  {
    title: t("feat.issuedCredential.props.expiresAt.label"),
    key: "expiresAt",
    width: 140,
    render: row => (row.expiresAt ? formatExactTime(row.expiresAt) : "—"),
  },
  {
    title: t("feat.issuedCredential.props.revokedAt.label"),
    key: "revokedAt",
    width: 140,
    render: row => (row.revokedAt ? formatExactTime(row.revokedAt) : "—"),
  },
]);

const rowKey = (row: IssuedCredentialAdminVO, index?: number) => String(row.id ?? `row-${index ?? 0}`);
</script>

<template>
  <NModal v-model:show="show" :title="title" preset="card" style="width: min(920px, 94vw)" @after-enter="reset">
    <p class="libci-text-note">{{ hint }}</p>
    <div v-if="mode === 'byScope'" class="libci-row">
      <EnumSelect
        v-model="scopeType"
        :options="ENUMS.issuedCredentialScope"
        :placeholder="t('feat.issuedCredential.filters.scopeType.placeholder')"
        style="width: 180px"
      />
      <NInput
        v-model:value="scopeId"
        :placeholder="t('feat.issuedCredential.filters.scopeId.placeholder')"
        clearable
        style="width: 220px"
        @keyup.enter="submit"
      />
    </div>
    <NDatePicker
      v-else
      v-model:value="before"
      :placeholder="t('feat.issuedCredential.query.expiring.props.before.placeholder')"
      clearable
      style="width: 260px"
      type="datetime"
    />
    <div class="libci-form__actions libci-form__actions--dialog">
      <NButton :disabled="!canSubmit" :loading="loading" type="primary" @click="submit">
        {{ t("feat.issuedCredential.query.action.search.label") }}
      </NButton>
    </div>

    <WidgetState v-if="query.error.value" :error="query.error.value" :retry="() => query.retry()" kind="error" />
    <template v-else-if="searched">
      <p v-if="!rows.length" class="libci-text-note">{{ t("feat.issuedCredential.query.empty") }}</p>
      <NDataTable v-else :columns="columns" :data="rows" :pagination="false" :row-key="rowKey" size="small" />
    </template>
  </NModal>
</template>
