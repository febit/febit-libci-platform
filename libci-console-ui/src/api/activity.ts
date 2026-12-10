/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type {
  KeysetPage,
  ProjectActivityDaily,
  ProjectActivityDailyQuery,
  ProjectActivityFilter,
  ProjectActivityPageQuery,
  ProjectActivityVO,
} from "@/api/schema";
import { defineApi, GET, SEARCH, typeOf } from "@/shared/http/dsl";

export const ProjectActivitiesApi = defineApi({
  search: SEARCH({
    url: "/projects/{projectId}/activities/search",
    returns: typeOf<KeysetPage<ProjectActivityVO>>(),
    path: typeOf<{ projectId: number }>(),
    query: typeOf<ProjectActivityPageQuery>(),
    body: typeOf<ProjectActivityFilter>(),
  }),
  dailyCounts: GET({
    url: "/projects/{projectId}/activities/daily-counts",
    returns: typeOf<ProjectActivityDaily[]>(),
    path: typeOf<{ projectId: number }>(),
    query: typeOf<ProjectActivityDailyQuery>(),
  }),
});
