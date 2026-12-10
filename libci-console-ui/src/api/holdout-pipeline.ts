/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { HoldoutPipelinePageQuery, HoldoutPipelineVO, KeysetPage } from "@/api/schema";

import { defineApi, DELETE, GET, POST, typeOf } from "@/shared/http/dsl";

export const AdminHoldoutPipelinesApi = defineApi({
  page: GET({
    url: "/admin/holdout-pipelines",
    returns: typeOf<KeysetPage<HoldoutPipelineVO>>(),
    query: typeOf<HoldoutPipelinePageQuery>(),
  }),
  sync: POST({
    url: "/admin/holdout-pipelines/{pipelineId}/sync",
    returns: typeOf<void>(),
    path: typeOf<{ pipelineId: number }>(),
  }),
  deleteById: DELETE({
    url: "/admin/holdout-pipelines/{pipelineId}",
    returns: typeOf<void>(),
    path: typeOf<{ pipelineId: number }>(),
  }),
});
