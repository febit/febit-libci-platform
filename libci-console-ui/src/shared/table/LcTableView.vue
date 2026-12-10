<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script generic="TRow, F" lang="ts" setup>
import type { DataTableBaseColumn, DataTableColumns, DataTableSortState } from "naive-ui";
import { NButton, NDataTable } from "naive-ui";
import type { VNodeChild } from "vue";
import { computed, getCurrentInstance, h, onMounted, watch } from "vue";
import type { CreateSummary } from "naive-ui/es/data-table/src/interface";
import type { AppError } from "@/shared/contract";
import type { TableSource } from "@/shared/table/source";
import { useI18n } from "vue-i18n";
import IconLucideInbox from "~icons/lucide/inbox";
import LoadingBars from "@/shared/components/ui/LoadingBars.vue";
import LcCursorLoadMore from "@/shared/table/LcCursorLoadMore.vue";
import { resolveErrorMessage } from "@/shared/i18n/errors";
import { sortOrderToWire } from "@/shared/table/urlSync";
import { logger } from "@/shared/utils/logger";

const props = withDefaults(
  defineProps<{
    source: TableSource<TRow, F>;
    columns: DataTableColumns<TRow>;
    expandable?: (row: TRow) => boolean;
    renderExpand?: (row: TRow) => VNodeChild;
    expandedRowKeys?: Array<string | number>;
    checkedRowKeys?: Array<string | number>;
    defaultExpandAll?: boolean;
  }>(),
  {
    expandable: undefined,
    renderExpand: undefined,
    expandedRowKeys: undefined,
    checkedRowKeys: undefined,
    defaultExpandAll: false,
  },
);

const emit = defineEmits<{
  (e: "row-click", row: TRow): void;
  (e: "update:checked-row-keys", keys: Array<string | number>): void;
  (e: "update:expanded-row-keys", keys: Array<string | number>): void;
}>();

const { t } = useI18n();
const instance = getCurrentInstance();
const hasRowClick = !!(instance?.vnode.props as Record<string, unknown> | undefined)?.onRowClick;

const hasSelectionCol = computed(() => props.columns.some(c => (c as { type?: string }).type === "selection"));
// A watch, not a setup-time check: columns are often filled asynchronously, after the first render.
watch(
  hasSelectionCol,
  hasSelection => {
    if (hasSelection && props.source.rowKey === undefined) {
      logger.warn(
        "table",
        "LcTableView 启用 type:'selection' 列但未在 store 配置 rowKey：勾选态将基于行索引，排序/分页后会错乱，请在 config 传入 rowKey。",
      );
    }
  },
  { immediate: true },
);

const rows = computed(() => props.source.rows.value);
const loading = computed(() => {
  const k = props.source.state.value.kind;
  return k === "idle" || k === "loading";
});
const sortState = computed(() => props.source.sortState.value);
const checkedRowKeys = computed<Array<string | number>>(() => props.checkedRowKeys ?? []);
const refreshing = computed(() => props.source.isRefreshing.value);

const pagination = props.source.pager.pagination;
const pagerFooter = props.source.pager.footer;
const cursorFooter = pagerFooter === LcCursorLoadMore;

const cursorSummary = computed<CreateSummary<Record<string, unknown>> | undefined>(() => {
  if (!cursorFooter) {
    return undefined;
  }
  const firstColumn = props.columns.find(col => {
    const candidate = col as { key?: string | number };
    return candidate.key != null;
  }) as { key?: string | number } | undefined;
  const cellKey = firstColumn?.key == null ? "id" : String(firstColumn.key);
  return () => ({
    [cellKey]: {
      colSpan: props.columns.length,
      value: h(LcCursorLoadMore, { pager: props.source.pager as never }),
    },
  });
});

const errorObj = computed<AppError | undefined>(() => props.source.error.value);

const hasErrorData = computed(() => {
  const s = props.source.state.value;
  return s.kind === "error" && s.data !== undefined;
});
const blockingError = computed(() => !!errorObj.value && !hasErrorData.value);
const errorText = computed(() =>
  errorObj.value ? resolveErrorMessage(errorObj.value.code, errorObj.value.message) : "",
);
const errorTitle = computed(() => {
  const err = errorObj.value;
  if (!err) {
    return "";
  }
  if (err.httpStatus === 404) {
    return t("cmp.tableView.notFound");
  }
  if (err.httpStatus && err.httpStatus >= 500) {
    return t("cmp.tableView.serverError");
  }
  return t("cmp.tableView.loadFailed");
});

onMounted(() => {
  props.source.reload();
});

function sumColumnMinWidth(cols: DataTableColumns<TRow>): number {
  let total = 0;
  for (const col of cols) {
    const { type, width, minWidth } = col as { type?: string; width?: number; minWidth?: number };
    total += type === "selection" ? (width ?? minWidth ?? 48) : (width ?? minWidth ?? 0);
  }
  return total;
}

// Column widths are the scroll contract: a table never scrolls narrower than its declared minimum.
const scrollX = computed(() => sumColumnMinWidth(props.columns));

function asRow(row: RowData): TRow {
  return row as TRow;
}

const resolvedExpandable = computed<((row: RowData) => boolean) | undefined>(() => {
  const expandable = props.expandable;
  if (!expandable) {
    return undefined;
  }
  return (row: RowData): boolean => expandable(asRow(row));
});

const resolvedRenderExpand = computed<((row: RowData) => VNodeChild) | undefined>(() => {
  const renderExpand = props.renderExpand;
  if (!renderExpand) {
    return undefined;
  }
  return (row: RowData): VNodeChild => renderExpand(asRow(row));
});

const resolvedColumns = computed<DataTableColumns<TRow>>(() => {
  const base = props.columns.map(col => {
    const baseColumn = col as DataTableBaseColumn<TRow>;
    if (baseColumn.sorter === undefined) {
      return col;
    }
    const sorted = sortState.value.columnKey === baseColumn.key;
    return {
      ...col,
      sortOrder: sorted ? (sortState.value.order ?? false) : false,
    } as DataTableBaseColumn<TRow>;
  });

  if (props.renderExpand) {
    const expandCol = {
      type: "expand" as const,
      width: 24,
      minWidth: 24,
      expandable: resolvedExpandable.value,
      renderExpand: resolvedRenderExpand.value,
      render: () => null,
    } as DataTableColumns<TRow>[number];
    const selectionIdx = base.findIndex(candidate => (candidate as { type?: string }).type === "selection");
    if (selectionIdx >= 0) {
      base.splice(selectionIdx + 1, 0, expandCol);
    } else {
      base.unshift(expandCol);
    }
  }
  return base;
});

function changeSort(state: DataTableSortState | DataTableSortState[] | null) {
  const s = Array.isArray(state) ? state[0] : state;
  if (!s || s.order === false) {
    return props.source.clearSort();
  }
  return props.source.setSort(s.columnKey, sortOrderToWire(s.order));
}

type RowData = Record<string, unknown>;
type RowKey = string | number;

function tableRowKey(row: RowData, index?: number): RowKey {
  return props.source.getRowKey(row as TRow, index ?? 0);
}

const rowProps = (row: TRow) => ({
  ...(hasRowClick ? { onClick: () => emit("row-click", row), style: "cursor: pointer" } : {}),
  class: checkedRowKeys.value.some(key => key === tableRowKey(row as RowData)) ? "libci-row-checked" : undefined,
});

function handleCheckedRowKeys(keys: Array<string | number>) {
  emit("update:checked-row-keys", keys);
}
</script>

<template>
  <div class="libci-table-view libci-fill-col">
    <div v-if="errorObj && hasErrorData" class="libci-table-view__error-bar" role="alert">
      <span class="libci-table-view__error-bar-text libci-truncate"> {{ errorTitle }}：{{ errorText }} </span>
      <NButton size="small" tertiary type="primary" @click="props.source.retry()">
        {{ t("cmp.tableView.action.retry.label") }}
      </NButton>
    </div>
    <div :aria-busy="loading || refreshing || undefined" class="libci-table-view__body">
      <NDataTable
        :bordered="false"
        :checked-row-keys="checkedRowKeys"
        :columns="resolvedColumns"
        :data="rows as unknown as Record<string, unknown>[]"
        :default-expand-all="defaultExpandAll"
        :expanded-row-keys="expandedRowKeys"
        :pagination="pagination"
        :row-key="tableRowKey"
        :row-props="rowProps"
        :scroll-x="scrollX"
        :single-line="false"
        :summary="cursorSummary"
        flex-height
        remote
        size="small"
        style="flex: 1 1 0%; min-height: 0"
        @update:expanded-row-keys="(keys: Array<string | number>) => emit('update:expanded-row-keys', keys)"
        @update:page="(p: number) => props.source.gotoPage?.(p)"
        @update:page-size="(s: number) => props.source.setPageSize?.(s)"
        @update:sorter="changeSort"
        @update:checked-row-keys="handleCheckedRowKeys"
      >
        <template #empty>
          <div v-if="loading" class="libci-table-view__loading" role="status">
            <LoadingBars :size="32" />
            <span class="libci-sr-only">{{ t("cmp.tableView.loading") }}</span>
          </div>
          <div v-else-if="blockingError" class="libci-table-view__error-state" role="alert">
            <slot :error="errorObj" name="error">
              <div class="libci-table-view__error-title">
                {{ errorTitle }}
              </div>
              <div class="libci-table-view__error-desc">
                {{ errorText }}
              </div>
              <NButton type="primary" @click="props.source.retry()">
                {{ t("cmp.tableView.action.retry.label") }}
              </NButton>
            </slot>
          </div>
          <div v-else class="libci-table-view__empty">
            <span aria-hidden="true" class="libci-empty-icon libci-table-view__empty-icon">
              <IconLucideInbox :size="18" />
            </span>
            <slot name="empty">{{ t("cmp.tableView.empty") }}</slot>
          </div>
        </template>
      </NDataTable>

      <!-- Inline cursor status lives in the table summary row; other pagers render below the table. -->
      <component :is="pagerFooter" v-if="pagerFooter && !cursorFooter" :pager="source.pager" />

      <!-- Refetch keeps the rows readable: the indicator is a corner badge, not a mask. -->
      <div v-if="refreshing" aria-busy="true" class="libci-table-view__refreshing" role="status">
        <LoadingBars :size="16" />
        <span class="libci-sr-only">{{ t("cmp.tableView.loading") }}</span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.libci-table-view__error-bar {
  display: flex;
  align-items: center;
  gap: var(--space-md);
  padding: var(--space-6) var(--space-md);
  background: var(--libci-color-danger-soft);
  color: var(--libci-color-danger);
  font-size: var(--text-base);
}

.libci-table-view__error-bar-text {
  flex: 1;
  min-width: 0;
}

.libci-table-view__body {
  position: relative;
  display: flex;
  flex-direction: column;
  flex: 1;
  min-height: 0;
}

/* Load state: glyph only, the label stays screen-reader only. The fade lives in LoadingBars. */
.libci-table-view__loading {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--space-section) 0;
}

.libci-table-view__empty {
  align-items: center;
  display: flex;
  flex-direction: column;
}

.libci-table-view__empty-icon {
  margin: 0 auto var(--space-sm);
}

/* Refetch keeps the rows readable: the indicator is a corner badge, not a mask. */
.libci-table-view__refreshing {
  position: absolute;
  top: var(--space-6);
  right: var(--space-10);
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--space-2) var(--space-6);
  border-radius: var(--radius-sm);
  background: var(--libci-color-bg-elevated);
  box-shadow: var(--libci-color-shadow-sm);
}

.libci-table-view__error-state {
  align-items: center;
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
  max-width: 420px;
  margin: 0 auto;
  text-align: center;
}

.libci-table-view__error-title {
  font-size: var(--text-lg);
  font-weight: 600;
  color: var(--libci-color-danger);
}

.libci-table-view__error-desc {
  font-size: var(--text-md);
  color: var(--libci-color-text-secondary);
  line-height: 1.5;
}

/* Cursor pagers (load-more / prev-next) render below the table; give the bar its own alignment,
   spacing and a hairline divider so it reads as a control strip, not part of the grid. */
.libci-table-view :deep(.libci-table-view__pager) {
  display: flex;
  align-items: center;
  gap: var(--space-md);
  flex: 0 0 auto;
  padding: var(--space-md) var(--space-md) 0;
  margin-top: var(--space-xs);
  border-top: 1px solid var(--libci-color-border);
}

.libci-table-view :deep(.libci-table-view__pager--end) {
  justify-content: center;
}

.libci-table-view :deep(.libci-table-view__pager.libci-table-view__pager--inline) {
  border-top: 0;
  justify-content: center;
  margin-top: 0;
  padding: var(--space-sm) var(--space-md);
}

.libci-table-view :deep(.libci-table-view__pager-suffix) {
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
  font-variant-numeric: tabular-nums;
  margin-left: var(--space-xs);
}

:deep(.n-data-table-empty) {
  color: var(--libci-color-text-tertiary);
  padding: var(--space-48) 0;
}

.libci-table-view :deep(.n-data-table-th--fixed-left),
.libci-table-view :deep(.n-data-table-th--fixed-right) {
  background-color: var(--n-merged-th-color);
}

.libci-table-view :deep(.n-data-table-th) {
  font-weight: 600;
  color: var(--libci-color-text-secondary);
  letter-spacing: 0.02em;
  transition: background-color var(--transition-base) var(--ease-standard);
}

.libci-table-view :deep(.n-data-table-tr:hover .n-data-table-td) {
  background-color: var(--libci-color-bg-hover);
}

.libci-table-view :deep(.n-data-table-td--fixed-left),
.libci-table-view :deep(.n-data-table-th--fixed-left) {
  box-shadow: 2px 0 6px -3px var(--libci-color-table-pin-shadow);
}

.libci-table-view :deep(.n-data-table-td--fixed-right),
.libci-table-view :deep(.n-data-table-th--fixed-right) {
  box-shadow: -2px 0 6px -3px var(--libci-color-table-pin-shadow);
}
</style>
