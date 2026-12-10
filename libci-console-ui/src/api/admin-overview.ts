/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AdminOverviewCountsVO, AdminOverviewRunnerMaintenanceVO, HoldoutPipelineVO } from "@/api/schema";
import { defineApi, GET, typeOf } from "@/shared/http/dsl";

export const AdminOverviewApi = defineApi({
  counts: GET({
    url: "/admin/overview/counts",
    returns: typeOf<AdminOverviewCountsVO>(),
  }),
  runnerMaintenance: GET({
    url: "/admin/overview/runner-maintenance",
    returns: typeOf<AdminOverviewRunnerMaintenanceVO>(),
  }),
  holdoutPipelines: GET({
    url: "/admin/overview/holdout-pipelines",
    returns: typeOf<HoldoutPipelineVO[]>(),
  }),
});
