<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { computed, h, ref } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideBan from "~icons/lucide/ban";
import IconLucideClock from "~icons/lucide/clock";
import IconLucideLayers from "~icons/lucide/layers";
import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import IconLucideSearch from "~icons/lucide/search";
import type { DataTableColumns } from "naive-ui";
import { NInput } from "naive-ui";
import { useOffsetTableSource } from "@/shared/table/source";
import { queryEnumValue, queryString } from "@/shared/table/urlSync";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { AdminIssuedCredentialsApi } from "@/api";
import type { IssuedCredentialAdminVO, IssuedCredentialFilter, IssuedCredentialSubjectType } from "@/api/schema";
import { ENUMS } from "@/components/meta/enums";
import { MAX_NAME_LENGTH } from "@/validation/core";
import AdminIssuedCredentialLookupModal from "./components/AdminIssuedCredentialLookupModal.vue";
import AdminIssuedCredentialQueryModal from "./components/AdminIssuedCredentialQueryModal.vue";
import { credentialStatusOf, isExpired, renderCredentialEntityCell } from "./issuedCredentialShared";

const { t } = useI18n();

usePageTitle(() => t("feat.issuedCredential.title"));

type RevokedFilter = "active" | "revoked" | "all";
type ListFilter = Omit<
  IssuedCredentialFilter,
  "revoked" | "subjectType" | "subjectId" | "scopeId" | "signingKeyId" | "rotationGroup"
> & {
  revoked: RevokedFilter;
  subjectType: IssuedCredentialSubjectType | null;
  subjectId: string;
  scopeId: string;
  signingKeyId: string;
  rotationGroup: string;
};

const table = useOffsetTableSource<IssuedCredentialAdminVO, ListFilter>({
  rowKey: "id",
  filters: {
    q: "",
    revoked: "active",
    subjectType: null,
    subjectId: "",
    scopeType: null,
    scopeId: "",
    signingKeyId: "",
    rotationGroup: "",
  },
  url: {
    nav: true,
    read: q => {
      const out: Partial<ListFilter> = {};
      const keywords = queryString(q.q);
      const revoked = queryString(q.revoked);
      const subjectType = queryEnumValue(q.subjectType, ENUMS.issuedCredentialSubjectType);
      const subjectId = queryString(q.subjectId);
      const scopeType = queryEnumValue(q.scopeType, ENUMS.issuedCredentialScope);
      const scopeId = queryString(q.scopeId);
      const signingKeyId = queryString(q.signingKeyId);
      const rotationGroup = queryString(q.rotationGroup);
      if (keywords) {
        out.q = keywords;
      }
      if (revoked === "revoked" || revoked === "all") {
        out.revoked = revoked;
      }
      if (subjectType) {
        out.subjectType = subjectType;
      }
      if (subjectId) {
        out.subjectId = subjectId;
      }
      if (scopeType) {
        out.scopeType = scopeType;
      }
      if (scopeId) {
        out.scopeId = scopeId;
      }
      if (signingKeyId) {
        out.signingKeyId = signingKeyId;
      }
      if (rotationGroup) {
        out.rotationGroup = rotationGroup;
      }
      return out;
    },
    write: f => ({
      q: f.q || undefined,
      revoked: f.revoked === "active" ? undefined : f.revoked,
      subjectType: f.subjectType ?? undefined,
      subjectId: f.subjectId || undefined,
      scopeType: f.scopeType ?? undefined,
      scopeId: f.scopeId || undefined,
      signingKeyId: f.signingKeyId || undefined,
      rotationGroup: f.rotationGroup || undefined,
    }),
  },
  initialSize: 20,
  initialSort: ["expiresAt"],
  initialOrder: "asc",
  fetch: ({ page, filter }) =>
    AdminIssuedCredentialsApi.search({
      page,
      body: {
        q: filter.q || undefined,
        subjectType: filter.subjectType ?? undefined,
        subjectId: filter.subjectId || undefined,
        scopeType: filter.scopeType ?? undefined,
        scopeId: filter.scopeId || undefined,
        signingKeyId: filter.signingKeyId || undefined,
        rotationGroup: filter.rotationGroup || undefined,
        revoked: filter.revoked === "all" ? null : filter.revoked === "revoked",
      },
    }),
});
const { filters } = table;

const showLookup = ref(false);
const showScopeQuery = ref(false);
const showExpiringQuery = ref(false);

const { message } = useFeedback();
const revokeMutation = useMutation<number, void>(id => AdminIssuedCredentialsApi.revoke({ id }), {
  onSuccess: () => {
    message({ kind: "success", message: t("feat.issuedCredential.feedback.revoked.message") });
    void table.refresh();
  },
});

const revokedOptions = computed(() => [
  { label: t("feat.issuedCredential.filters.revoked.active"), value: "active" },
  { label: t("feat.issuedCredential.filters.revoked.revoked"), value: "revoked" },
  { label: t("feat.issuedCredential.filters.revoked.all"), value: "all" },
]);

const columns = computed<DataTableColumns<IssuedCredentialAdminVO>>(() => [
  {
    title: t("feat.issuedCredential.props.name.label"),
    key: "name",
    minWidth: 160,
    render: row => h("span", { class: row.revokedAt ? "libci-muted" : undefined }, row.name ?? "—"),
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
    title: t("feat.issuedCredential.props.rotationGroup.label"),
    key: "rotationGroup",
    minWidth: 160,
    render: row => h(CopyableText, { value: row.rotationGroup, mono: true }),
  },
  {
    title: t("feat.issuedCredential.props.status.label"),
    key: "revokedAt",
    width: 80,
    minWidth: 80,
    render: row => {
      const status = credentialStatusOf(row);
      return h(
        "span",
        { class: status === "active" ? undefined : "libci-muted", title: row.revokedBy ?? undefined },
        status === "revoked"
          ? t("feat.issuedCredential.status.revoked")
          : status === "expired"
            ? t("feat.issuedCredential.status.expired")
            : t("feat.issuedCredential.status.active"),
      );
    },
  },
  {
    title: t("feat.issuedCredential.props.expiresAt.label"),
    key: "expiresAt",
    width: 120,
    minWidth: 120,
    render: row => {
      if (row.revokedAt) {
        return h("span", { class: "libci-muted" }, "—");
      }
      if (isExpired(row)) {
        return h("span", { class: "libci-muted" }, t("feat.issuedCredential.status.expired"));
      }
      return h(RelativeTime, { value: row.expiresAt });
    },
  },
  {
    title: t("feat.issuedCredential.props.lastUsed.label"),
    key: "lastUsedAt",
    width: 165,
    minWidth: 165,
    render: row =>
      row.lastUsedAt
        ? h("span", {}, [
            h(RelativeTime, { value: row.lastUsedAt }),
            ` · ${t("feat.issuedCredential.props.hitsLastHour", { count: row.hitsLastHour ?? 0 })}`,
          ])
        : h("span", { class: "libci-muted" }, t("feat.issuedCredential.props.neverUsed")),
  },
  {
    title: t("feat.issuedCredential.props.issued.label"),
    key: "createdAt",
    width: 120,
    minWidth: 120,
    render: row => h("span", { title: row.createdBy ?? undefined }, h(RelativeTime, { value: row.createdAt })),
  },
  {
    title: t("base.props.ops"),
    key: "ops",
    width: 80,
    minWidth: 80,
    fixed: "right",
    render: row =>
      row.revokedAt
        ? null
        : h(ActionButton, {
            action: async () => {
              if (row.id != null) {
                await revokeMutation.run(row.id);
              }
            },
            ariaLabel: t("feat.issuedCredential.action.revoke.label"),
            confirm: true,
            confirmTitle: t("feat.issuedCredential.action.revoke.confirm.title", { name: row.name ?? "—" }),
            confirmText: t("base.action.confirm.label"),
            icon: IconLucideBan,
            tooltip: t("feat.issuedCredential.action.revoke.label"),
            tone: "danger",
          }),
  },
]);
</script>

<template>
  <section class="libci-page">
    <PageHeader :desc="t('feat.issuedCredential.desc')" :title="t('feat.issuedCredential.title')">
      <template #extra>
        <ActionButton
          :icon="IconLucideLayers"
          :tooltip="t('feat.issuedCredential.action.byScope.tooltip')"
          @click="showScopeQuery = true"
        />
        <ActionButton
          :icon="IconLucideClock"
          :tooltip="t('feat.issuedCredential.action.expiring.tooltip')"
          @click="showExpiringQuery = true"
        />
        <ActionButton
          :icon="IconLucideSearch"
          :tooltip="t('feat.issuedCredential.action.findByToken.tooltip')"
          @click="showLookup = true"
        />
        <ActionButton
          :action="
            async () => {
              await table.refresh();
            }
          "
          :icon="IconLucideRefreshCw"
          :tooltip="t('base.action.refresh.tooltip')"
        />
      </template>
    </PageHeader>

    <div class="libci-panel libci-panel--table">
      <LcTableToolbar :source="table">
        <LcTableToolbarFilter name="q">
          <KeywordsSearch
            v-model="filters.q"
            :maxlength="MAX_NAME_LENGTH"
            :placeholder="t('feat.issuedCredential.filters.q.placeholder')"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="subjectType">
          <EnumSelect
            v-model="filters.subjectType"
            :options="ENUMS.issuedCredentialSubjectType"
            :placeholder="t('feat.issuedCredential.filters.subjectType.placeholder')"
            clearable
            style="width: 150px"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="subjectId">
          <NInput
            v-model:value="filters.subjectId"
            :placeholder="t('feat.issuedCredential.filters.subjectId.placeholder')"
            clearable
            style="width: 150px"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="scopeType">
          <EnumSelect
            v-model="filters.scopeType"
            :options="ENUMS.issuedCredentialScope"
            :placeholder="t('feat.issuedCredential.filters.scopeType.placeholder')"
            clearable
            style="width: 150px"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="scopeId">
          <NInput
            v-model:value="filters.scopeId"
            :placeholder="t('feat.issuedCredential.filters.scopeId.placeholder')"
            clearable
            style="width: 170px"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="signingKeyId">
          <NInput
            v-model:value="filters.signingKeyId"
            :placeholder="t('feat.issuedCredential.filters.signingKeyId.placeholder')"
            clearable
            style="width: 170px"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="rotationGroup">
          <NInput
            v-model:value="filters.rotationGroup"
            :placeholder="t('feat.issuedCredential.filters.rotationGroup.placeholder')"
            clearable
            style="width: 180px"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="revoked">
          <SegmentedSwitcher v-model="filters.revoked" :options="revokedOptions" variant="filter" />
        </LcTableToolbarFilter>
      </LcTableToolbar>

      <LcTableView :columns="columns" :source="table">
        <template #empty>
          <span v-if="table.active.value">{{ t("feat.issuedCredential.empty.noMatch") }}</span>
          <span v-else>{{ t("feat.issuedCredential.empty.none") }}</span>
        </template>
      </LcTableView>
    </div>

    <AdminIssuedCredentialLookupModal v-model:show="showLookup" />
    <AdminIssuedCredentialQueryModal v-model:show="showScopeQuery" mode="byScope" />
    <AdminIssuedCredentialQueryModal v-model:show="showExpiringQuery" mode="expiring" />
  </section>
</template>

<style scoped>
.libci-issued-entity {
  align-items: center;
  display: inline-flex;
  gap: var(--space-xs);
}

.libci-issued-entity__icon {
  flex-shrink: 0;
}
</style>
