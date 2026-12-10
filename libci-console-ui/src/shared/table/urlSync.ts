/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { DataTableSortOrder } from "naive-ui";
import type { LocationQuery, LocationQueryRaw, LocationQueryValue } from "vue-router";
import type { OffsetReq } from "./pager";
import type { TableSortQuery, TableSortState } from "./source";

export function sortOrderToWire(order: DataTableSortOrder | undefined): "asc" | "desc" {
  return order === "descend" ? "desc" : "asc";
}

export function sortOrderFromWire(order: "asc" | "desc"): "ascend" | "descend" {
  return order === "desc" ? "descend" : "ascend";
}

export function sortToQuery(sort: TableSortState): TableSortQuery | undefined {
  if (sort.columnKey === undefined || sort.order === undefined || sort.order === false) {
    return undefined;
  }
  return { key: String(sort.columnKey), order: sortOrderToWire(sort.order) };
}

export function queryString(value: LocationQueryValue | readonly LocationQueryValue[] | undefined): string | undefined {
  const text = Array.isArray(value) ? value[0] : value;
  return typeof text === "string" && text !== "" ? text : undefined;
}

export function queryList(value: LocationQueryValue | readonly LocationQueryValue[] | undefined): string[] | undefined {
  const text = queryString(value);
  if (!text) {
    return undefined;
  }
  const list = text
    .split(",")
    .map(v => v.trim())
    .filter(Boolean);
  return list.length ? list : undefined;
}

export function queryEnumValue<T extends string>(
  value: LocationQueryValue | readonly LocationQueryValue[] | undefined,
  record: Record<T, unknown>,
): T | undefined {
  const text = queryString(value);
  return text && Object.hasOwn(record, text) ? (text as T) : undefined;
}

export function queryEnumList<T extends string>(
  value: LocationQueryValue | readonly LocationQueryValue[] | undefined,
  record: Record<T, unknown>,
): T[] | undefined {
  const list = queryList(value)?.filter(v => Object.hasOwn(record, v));
  return list?.length ? (list as T[]) : undefined;
}

export function queryPositiveInt(
  value: LocationQueryValue | readonly LocationQueryValue[] | undefined,
): number | undefined {
  const text = queryString(value);
  if (!text) {
    return undefined;
  }
  const n = Number(text);
  return Number.isSafeInteger(n) && n > 0 ? n : undefined;
}

export function readSortQuery(query: LocationQuery): TableSortQuery | undefined {
  const raw = queryString(query.sort);
  if (!raw) {
    return undefined;
  }
  const [key, order] = raw.split(":");
  return key && (order === "asc" || order === "desc") ? { key, order } : undefined;
}

export function writeSortQuery(sort: TableSortState): Record<string, string | undefined> {
  const query = sortToQuery(sort);
  return { sort: query ? `${query.key}:${query.order}` : undefined };
}

export function readNavQuery(query: LocationQuery): OffsetReq | undefined {
  const size = queryPositiveInt(query.size);
  const page = queryPositiveInt(query.page);
  if (!size || !page) {
    return undefined;
  }
  return { page, size };
}

export function writeNavQuery(req: OffsetReq): Record<string, string | undefined> {
  return { page: String(req.page), size: String(req.size) };
}

export function mergeQueryPatch(current: LocationQuery, patch: Record<string, string | undefined>): LocationQueryRaw {
  const next: Record<string, string> = {};
  for (const [key, value] of Object.entries(current)) {
    if (typeof value === "string") {
      next[key] = value;
    }
  }
  for (const [key, value] of Object.entries(patch)) {
    if (value === undefined) {
      delete next[key];
    } else {
      next[key] = value;
    }
  }
  return next;
}

export function sameQuery(a: LocationQuery, b: LocationQueryRaw): boolean {
  const keys = new Set([...Object.keys(a), ...Object.keys(b)]);
  for (const key of keys) {
    const left = Array.isArray(a[key]) ? JSON.stringify(a[key]) : a[key];
    const right = b[key];
    if (left !== right) {
      return false;
    }
  }
  return true;
}
