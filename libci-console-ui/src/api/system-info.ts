/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { SystemInfoVO } from "@/api/schema";
import { defineApi, GET, typeOf } from "@/shared/http/dsl";

export const AdminSystemInfoApi = defineApi({
  info: GET({
    url: "/admin/system/info",
    returns: typeOf<SystemInfoVO>(),
  }),
});
