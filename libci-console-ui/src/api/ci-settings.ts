/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { CiSettingsEmptyForm, CiSettingsFilter, CiSettingsUpsertForm, CiSettingsVO } from "@/api/schema";
import type { Page } from "@/shared/contract";

import { defineApi, DELETE, GET, LIST, PUT, SEARCH, typeOf } from "@/shared/http/dsl";

export const GitRepoCiSettingsApi = defineApi({
  find: GET({
    url: "/git-repos/{repoId}/ci-settings/{key}",
    returns: typeOf<CiSettingsVO>(),
    path: typeOf<{ repoId: string; key: string }>(),
  }),
  search: SEARCH({
    url: "/git-repos/{repoId}/ci-settings/search",
    returns: typeOf<Page<CiSettingsVO>>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<CiSettingsFilter>(),
  }),
  /** Contract: the backend applies the platform default when blank. */
  effectiveConfigPath: GET({
    url: "/git-repos/{repoId}/ci-settings/config-path/effective",
    returns: typeOf<string>(),
    path: typeOf<{ repoId: string }>(),
  }),
  list: LIST({
    url: "/git-repos/{repoId}/ci-settings/list",
    returns: typeOf<CiSettingsVO[]>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<CiSettingsEmptyForm>(),
  }),
  upsert: PUT({
    url: "/git-repos/{repoId}/ci-settings/{key}",
    returns: typeOf<CiSettingsVO>(),
    path: typeOf<{ repoId: string; key: string }>(),
    body: typeOf<CiSettingsUpsertForm>(),
  }),
  remove: DELETE({
    url: "/git-repos/{repoId}/ci-settings/{key}",
    returns: typeOf<void>(),
    path: typeOf<{ repoId: string; key: string }>(),
  }),
});
