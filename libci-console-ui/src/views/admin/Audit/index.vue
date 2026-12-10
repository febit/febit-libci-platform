<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DataTableColumns } from "naive-ui";
import type { ActorType, OperationSeverity, SysAuditAdminVO, SysAuditObjectType } from "@/api/schema";
import type { DateRangeValue } from "@/shared/components/ui/DateRangePicker.vue";
import DateRangePicker, { recentMonthsRange } from "@/shared/components/ui/DateRangePicker.vue";
import { computed, h } from "vue";
import { SysAuditsApi } from "@/api";
import { useCursorTableSource } from "@/shared/table/source";
import { queryEnumList, queryString } from "@/shared/table/urlSync";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { ENUMS } from "@/components/meta/enums";
import { renderActor, renderDetail, renderObject, renderSummary } from "./detail";

interface AuditFilterState {
  objectTypes: SysAuditObjectType[] | null;
  severities: OperationSeverity[] | null;
  actorTypes: ActorType[] | null;
  dateRange: DateRangeValue;
}

const { t } = useI18n();

usePageTitle(() => t("feat.audit.title"));

const table = useCursorTableSource<SysAuditAdminVO, AuditFilterState>({
  rowKey: row => row.id ?? `${row.createdAt}-${row.actorRef ?? ""}-${row.type}-${row.objectId ?? ""}`,
  initialSize: 50,
  append: true,
  filters: {
    objectTypes: null,
    severities: null,
    actorTypes: null,
    dateRange: recentMonthsRange(3),
  },
  url: {
    read: q => {
      const out: Partial<AuditFilterState> = {};
      const objectTypes = queryEnumList(q.objectTypes, ENUMS.sysAuditObjectType);
      const severities = queryEnumList(q.severities, ENUMS.operationSeverity);
      const actorTypes = queryEnumList(q.actorTypes, ENUMS.actorType);
      const from = queryString(q.from);
      const to = queryString(q.to);
      if (objectTypes) {
        out.objectTypes = objectTypes;
      }
      if (severities) {
        out.severities = severities;
      }
      if (actorTypes) {
        out.actorTypes = actorTypes;
      }
      if (from && to) {
        out.dateRange = { from, to };
      }
      return out;
    },
    write: f => ({
      objectTypes: f.objectTypes?.length ? f.objectTypes.join(",") : undefined,
      severities: f.severities?.length ? f.severities.join(",") : undefined,
      actorTypes: f.actorTypes?.length ? f.actorTypes.join(",") : undefined,
      from: f.dateRange?.from,
      to: f.dateRange?.to,
    }),
  },
  fetch: ({ after, size, filter }) =>
    SysAuditsApi.search({
      size,
      body: {
        beforeId: after != null ? String(after) : undefined,
        objectTypes: filter.objectTypes ?? undefined,
        severities: filter.severities ?? undefined,
        actorTypes: filter.actorTypes ?? undefined,
        ...filter.dateRange,
      },
    }),
});

const columns = computed<DataTableColumns<SysAuditAdminVO>>(() => [
  {
    title: t("entity.projectActivity.props.outcome.label"),
    key: "outcome",
    width: 90,
    render: row =>
      h(EnumDisplay, { options: ENUMS.operationOutcome, value: row.outcome, class: "libci-stream-status" }),
  },
  {
    title: t("entity.projectActivity.props.actor.label"),
    key: "actor",
    width: 160,
    render: renderActor,
  },
  {
    title: t("entity.projectActivity.props.activity.label"),
    key: "summary",
    minWidth: 240,
    render: renderSummary,
  },
  {
    title: t("entity.projectActivity.props.object.label"),
    key: "object",
    width: 180,
    render: renderObject,
  },
  {
    title: t("entity.projectActivity.props.time.label"),
    key: "createdAt",
    width: 140,
    render: row => h(RelativeTime, { value: row.createdAt }),
  },
]);
</script>

<template>
  <section class="libci-page libci-audit-page">
    <PageHeader :desc="t('feat.audit.desc')" :title="t('feat.audit.title')" />
    <div class="libci-panel libci-panel--table">
      <LcTableToolbar :source="table">
        <LcTableToolbarFilter name="objectTypes">
          <EnumSelect
            v-model="table.filters.objectTypes"
            :options="ENUMS.sysAuditObjectType"
            :placeholder="t('feat.audit.filters.objectType.placeholder')"
            clearable
            multiple
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="severities">
          <EnumSelect
            v-model="table.filters.severities"
            :options="ENUMS.operationSeverity"
            :placeholder="t('feat.audit.filters.severity.placeholder')"
            clearable
            multiple
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="actorTypes">
          <EnumSelect
            v-model="table.filters.actorTypes"
            :options="ENUMS.actorType"
            :placeholder="t('feat.audit.filters.actorType.placeholder')"
            clearable
            multiple
          />
        </LcTableToolbarFilter>

        <template #actions>
          <LcTableToolbarFilter name="dateRange">
            <DateRangePicker
              v-model="table.filters.dateRange"
              :placeholder="t('feat.audit.filters.date.placeholder')"
            />
          </LcTableToolbarFilter>
        </template>
      </LcTableToolbar>

      <LcTableView :columns="columns" :render-expand="renderDetail" :source="table">
        <template #empty>
          <span v-if="table.active.value">{{ t("feat.audit.empty.noMatch") }}</span>
          <span v-else>{{ t("feat.audit.empty.none") }}</span>
        </template>
      </LcTableView>
    </div>
  </section>
</template>

<style>
/* h()-rendered cells land in the NDataTable subtree where scoped styles miss them: keep this block unscoped. */
.libci-audit-page .libci-filters .n-select {
  width: 160px;
}

.libci-audit-verb {
  color: var(--libci-color-text-primary);
}

.libci-audit-object-cell {
  display: inline-flex;
  align-items: center;
  gap: var(--space-6);
  min-width: 0;
  max-width: 100%;
}

.libci-audit-object-icon {
  flex-shrink: 0;
  width: 14px;
  font-size: var(--text-md);
  line-height: 1;
}

.libci-audit-object {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
