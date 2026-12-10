/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectMemberIdListForm, ProjectMembershipVO } from "@/api/schema";

import { defineApi, GET, numericId, POST, typeOf } from "@/shared/http/dsl";

export const ProjectMembershipsApi = defineApi({
  myMembership: GET({
    url: "/projects/{id}/my-membership",
    returns: typeOf<ProjectMembershipVO>(),
    path: typeOf<{ id: string | number }>(),
    transform: { id: numericId },
  }),
  myMemberships: POST({
    url: "/projects/my-memberships",
    returns: typeOf<ProjectMembershipVO[]>(),
    body: typeOf<ProjectMemberIdListForm>(),
  }),
});
