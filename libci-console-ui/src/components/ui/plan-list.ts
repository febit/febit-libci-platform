/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ActionHandler, AppError } from "@/shared/contract";

export type PlanState = "pending" | "running" | "done" | "failed" | "partial";

export interface PlanItem {
  id: string;
  label: string;
  state: PlanState;
  stateLabel: string;
  data?: unknown;
}

export interface PlanGroup {
  key: string;
  title: string;
  action: string;
  state: PlanState;
  items: PlanItem[];
  emptyText: string;
  loading?: boolean;
  error?: AppError | null;
  retry?: ActionHandler;
}
