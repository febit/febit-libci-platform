<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DataTableColumns } from "naive-ui";
import type { VNode, VNodeChild } from "vue";
import { computed, h } from "vue";
import type {
  ActorType,
  OperationAction,
  OperationOutcome,
  OperationSeverity,
  ProjectActivityObjectType,
  ProjectActivityVO,
} from "@/api/schema";
import type { DateRangeValue } from "@/shared/components/ui/DateRangePicker.vue";
import { recentMonthsRange } from "@/shared/components/ui/DateRangePicker.vue";
import { storeToRefs } from "pinia";
import IconLucideSlidersHorizontal from "~icons/lucide/sliders-horizontal";
import { ProjectActivitiesApi } from "@/api";
import { useCursorTableSource } from "@/shared/table/source";
import { queryEnumList, queryString } from "@/shared/table/urlSync";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { ENUMS } from "@/components/meta/enums";
import { useProjectStore } from "@/stores/project";
import { mergeActivityFilters, pickFromEnum } from "./filterCodec";
import { renderActor, renderExpand, renderSummary } from "./render";

interface ActivityFilterState {
  severities: OperationSeverity[] | null;
  objectTypes: ProjectActivityObjectType[] | null;
  actions: OperationAction[] | null;
  outcomes: OperationOutcome[] | null;
  actorTypes: ActorType[] | null;
  dateRange: DateRangeValue;
}

const { t } = useI18n();
const projectStore = useProjectStore();
const { projectId } = storeToRefs(projectStore);

usePageTitle(computed(() => t("feat.projectActivities.title")));

const table = useCursorTableSource<ProjectActivityVO, ActivityFilterState>({
  rowKey: row => row.id ?? `${row.createdAt}-${row.actorRef ?? ""}-${row.type}-${row.objectId ?? ""}`,
  initialSize: 50,
  append: true,
  filters: {
    severities: null,
    objectTypes: null,
    actions: null,
    outcomes: null,
    actorTypes: null,
    dateRange: recentMonthsRange(3),
  },
  url: {
    read: q => {
      const out: Partial<ActivityFilterState> = {};
      const severities = queryEnumList(q.severities, ENUMS.operationSeverity);
      const objectTypes = queryEnumList(q.objectTypes, ENUMS.activityObjectType);
      const actions = queryEnumList(q.actions, ENUMS.operationAction);
      const outcomes = queryEnumList(q.outcomes, ENUMS.operationOutcome);
      const actorTypes = queryEnumList(q.actorTypes, ENUMS.actorType);
      const from = queryString(q.from);
      const to = queryString(q.to);
      if (severities) {
        out.severities = severities;
      }
      if (objectTypes) {
        out.objectTypes = objectTypes;
      }
      if (actions) {
        out.actions = actions;
      }
      if (outcomes) {
        out.outcomes = outcomes;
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
      severities: f.severities?.length ? f.severities.join(",") : undefined,
      objectTypes: f.objectTypes?.length ? f.objectTypes.join(",") : undefined,
      actions: f.actions?.length ? f.actions.join(",") : undefined,
      outcomes: f.outcomes?.length ? f.outcomes.join(",") : undefined,
      actorTypes: f.actorTypes?.length ? f.actorTypes.join(",") : undefined,
      from: f.dateRange?.from,
      to: f.dateRange?.to,
    }),
  },
  fetch: ({ after, size, filter }) =>
    ProjectActivitiesApi.search({
      projectId: projectId.value as number,
      size,
      body: {
        beforeId: after != null ? String(after) : undefined,
        severities: filter.severities ?? undefined,
        objectTypes: filter.objectTypes ?? undefined,
        actions: filter.actions ?? undefined,
        outcomes: filter.outcomes ?? undefined,
        actorTypes: filter.actorTypes ?? undefined,
        ...filter.dateRange,
      },
    }),
});

function enumOptions(record: Record<string, { label: () => string }>): Array<{ value: string; label: string }> {
  return Object.entries(record).map(([value, item]) => ({ value, label: item.label() }));
}

const moreFilterLabelMap = computed(() => {
  const map = new Map<string, string>();
  for (const record of [ENUMS.operationSeverity, ENUMS.operationOutcome, ENUMS.actorType]) {
    for (const [value, item] of Object.entries(record)) {
      map.set(value, item.label());
    }
  }
  return map;
});

const moreFiltersValue = computed<Array<string> | null>({
  get: () =>
    mergeActivityFilters({
      severities: table.filters.severities,
      outcomes: table.filters.outcomes,
      actorTypes: table.filters.actorTypes,
    }),
  set: value => {
    const picked = new Set((value ?? []).map(String));
    table.filters.severities = pickFromEnum(ENUMS.operationSeverity, picked) as OperationSeverity[] | null;
    table.filters.outcomes = pickFromEnum(ENUMS.operationOutcome, picked) as OperationOutcome[] | null;
    table.filters.actorTypes = pickFromEnum(ENUMS.actorType, picked) as ActorType[] | null;
  },
});

const moreFilterOptions = computed(() => [
  {
    type: "group",
    label: t("entity.projectActivity.filters.severity.label"),
    children: enumOptions(ENUMS.operationSeverity),
  },
  {
    type: "group",
    label: t("entity.projectActivity.filters.outcome.label"),
    children: enumOptions(ENUMS.operationOutcome),
  },
  { type: "group", label: t("entity.projectActivity.filters.actorType.label"), children: enumOptions(ENUMS.actorType) },
]);

function renderGroupTitle(label: string): VNode {
  return h("div", { class: "libci-more-filters__group-title" }, label);
}

function renderMoreOption(info: { node: VNode; option: { type?: string; label?: string } }): VNodeChild {
  if (info.option.type === "group") {
    return renderGroupTitle(info.option.label ?? "");
  }
  return info.node;
}

const moreFiltersSummary = computed(() => {
  const values = moreFiltersValue.value ?? [];
  if (!values.length) {
    return t("entity.projectActivity.filters.more.label");
  }
  return values.map(v => moreFilterLabelMap.value.get(v) ?? v).join(", ");
});

const moreFilterCount = computed(() => {
  const selections = [table.filters.severities, table.filters.outcomes, table.filters.actorTypes];
  return selections.filter(selected => (selected?.length ?? 0) > 0).length;
});

const columns = computed<DataTableColumns<ProjectActivityVO>>(() => [
  {
    title: t("entity.projectActivity.props.outcome.label"),
    key: "outcome",
    width: 60,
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
    minWidth: 260,
    render: renderSummary,
  },
  {
    title: t("entity.projectActivity.props.object.label"),
    key: "object",
    width: 180,
    render: row => h(ActivityObject, { row, fullPath: projectStore.fullPath }),
  },
  {
    title: t("entity.projectActivity.props.time.label"),
    key: "createdAt",
    width: 160,
    render: row => h(RelativeTime, { value: row.createdAt }),
  },
]);
</script>

<template>
  <section v-if="projectId" class="libci-page libci-activity-page">
    <PageHeader :desc="t('feat.projectActivities.desc')" :title="t('feat.projectActivities.title')" />
    <div class="libci-panel libci-panel--table">
      <LcTableToolbar :source="table">
        <LcTableToolbarFilter name="objectTypes">
          <EnumSelect
            v-model="table.filters.objectTypes"
            :options="ENUMS.activityObjectType"
            :placeholder="t('entity.projectActivity.filters.objectType.placeholder')"
            clearable
            multiple
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="actions">
          <EnumSelect
            v-model="table.filters.actions"
            :options="ENUMS.operationAction"
            :placeholder="t('entity.projectActivity.filters.action.placeholder')"
            clearable
            multiple
          />
        </LcTableToolbarFilter>
        <NPopselect
          v-model:value="moreFiltersValue"
          :options="moreFilterOptions"
          :render-option="renderMoreOption"
          multiple
          scrollable
          trigger="click"
        >
          <NButton
            :class="{ 'libci-more-filters--active': moreFilterCount > 0 }"
            :title="moreFiltersSummary"
            class="libci-more-filters"
            quaternary
          >
            <IconLucideSlidersHorizontal class="libci-more-filters__icon" />
            <span class="libci-more-filters__label libci-truncate">{{ moreFiltersSummary }}</span>
            <span v-if="moreFilterCount > 0" class="libci-more-filters__count">{{ moreFilterCount }}</span>
          </NButton>
        </NPopselect>

        <template #actions>
          <LcTableToolbarFilter name="dateRange">
            <DateRangePicker
              v-model="table.filters.dateRange"
              :placeholder="t('entity.projectActivity.filters.date.placeholder')"
            />
          </LcTableToolbarFilter>
        </template>
      </LcTableToolbar>
      <LcTableView :columns="columns" :render-expand="renderExpand" :source="table">
        <template #empty>
          <span v-if="table.active.value">{{ t("feat.projectActivities.empty.noMatch") }}</span>
          <span v-else>{{ t("feat.projectActivities.empty.none") }}</span>
        </template>
      </LcTableView>
    </div>
  </section>
</template>

<style>
/* Must stay unscoped: h()-rendered cells live in the NDataTable subtree and NPopover teleports to body. */

/* render-option replaces naive's group-header node wholesale: the padding must be supplied here. */
.libci-more-filters__group-title {
  padding: var(--space-sm) var(--n-option-padding-right, var(--space-md)) var(--space-xs)
    var(--n-option-padding-left, var(--space-md));
  margin-bottom: var(--space-xs);
  border-bottom: 1px solid var(--libci-color-border);
  font-size: var(--text-sm);
  font-weight: 600;
  color: var(--libci-color-text-secondary);
}

.libci-activity-page .libci-filters .n-select {
  width: 150px;
}

/* Overriding the shared .libci-activity-verb requires the page-root anchor. */
.libci-activity-page .libci-activity-verb {
  color: var(--libci-color-text-primary);
}

.libci-activity-suffix {
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-sm);
}

.libci-activity-detail__reason {
  display: flex;
  align-items: baseline;
  gap: var(--space-10);
  padding: var(--space-6) var(--space-10);
  margin-bottom: var(--space-10);
  background: var(--libci-color-bg);
  border-left: 3px solid var(--libci-color-danger);
  border-radius: 0 var(--radius-md) var(--radius-md) 0;
}

.libci-activity-detail__reason .libci-stream-detail__key {
  flex-shrink: 0;
  color: var(--libci-color-danger);
}

.libci-activity-detail__reason-text {
  font-size: var(--text-base);
  color: var(--libci-color-text-primary);
  overflow-wrap: anywhere;
}

.libci-activity-detail__compare {
  display: inline-flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: var(--space-sm);
}

.libci-activity-detail__old {
  color: var(--libci-color-text-tertiary);
  text-decoration: line-through;
  text-decoration-color: var(--libci-color-border);
}

.libci-activity-detail__new {
  color: var(--libci-color-text-primary);
  font-weight: 600;
}

.libci-activity-detail__arrow {
  color: var(--libci-color-text-tertiary);
}

.libci-activity-detail__tags {
  align-items: center;
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-xs);
}

.libci-activity-link {
  color: var(--libci-color-primary);
  word-break: break-all;
}

.libci-activity-link:hover {
  text-decoration: underline;
}

.libci-activity-detail__empty {
  font-size: var(--text-base);
  opacity: 0.5;
}

/* Must stay unscoped: the NPopover teleports to body. */
.libci-activity-actor-pop {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  padding: var(--space-xs) var(--space-2);
}

.libci-activity-actor-pop__name {
  font-size: var(--text-md);
  font-weight: 600;
}

.libci-activity-actor-pop__id {
  font-size: var(--text-sm);
  color: var(--libci-color-text-secondary);
  font-family: var(--font-mono);
}
</style>
