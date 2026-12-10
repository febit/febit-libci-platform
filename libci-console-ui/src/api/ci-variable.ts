/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type {
  CiVariableFilter,
  CiVariableUnmaskQuery,
  CiVariableUpsertForm,
  CiVariableVO,
  CiVarNamespaceBriefVO,
  CiVarNamespaceFilter,
  CiVarNamespaceUpsertForm,
} from "@/api/schema";
import { UNIVERSAL_VAR_NAMESPACE } from "@/api/schema";
import type { Page } from "@/shared/contract";
import { defineApi, DELETE, GET, LIST, POST, PUT, SEARCH, typeOf } from "@/shared/http/dsl";

export const ProjectCiVariablesApi = defineApi({
  list: LIST({
    url: "/projects/{projectId}/ci-variables/list",
    returns: typeOf<CiVariableVO[]>(),
    path: typeOf<{ projectId: number }>(),
    body: typeOf<CiVariableFilter>(),
  }),
  search: SEARCH({
    url: "/projects/{projectId}/ci-variables/search",
    returns: typeOf<Page<CiVariableVO>>(),
    path: typeOf<{ projectId: number }>(),
    body: typeOf<CiVariableFilter>(),
  }),
  upsert: POST({
    url: "/projects/{projectId}/ci-variables",
    returns: typeOf<CiVariableVO>(),
    path: typeOf<{ projectId: number }>(),
    body: typeOf<CiVariableUpsertForm>(),
  }),
  update: PUT({
    url: "/projects/{projectId}/ci-variables/{key}/{namespace}",
    returns: typeOf<CiVariableVO>(),
    path: typeOf<{ projectId: number; key: string; namespace: string }>(),
    body: typeOf<CiVariableUpsertForm>(),
  }),
  remove: DELETE({
    url: "/projects/{projectId}/ci-variables/{key}/{namespace}",
    returns: typeOf<void>(),
    path: typeOf<{ projectId: number; key: string; namespace: string }>(),
  }),
  find: GET({
    url: "/projects/{projectId}/ci-variables/{key}/{namespace}",
    returns: typeOf<CiVariableVO>(),
    path: typeOf<{ projectId: number; key: string; namespace: string }>(),
    query: typeOf<CiVariableUnmaskQuery>(),
  }),
});

export const GitRepoCiVariablesApi = defineApi({
  list: LIST({
    url: "/git-repos/{repoId}/ci-variables/list",
    returns: typeOf<CiVariableVO[]>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<CiVariableFilter>(),
  }),
  search: SEARCH({
    url: "/git-repos/{repoId}/ci-variables/search",
    returns: typeOf<Page<CiVariableVO>>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<CiVariableFilter>(),
  }),
  upsert: POST({
    url: "/git-repos/{repoId}/ci-variables",
    returns: typeOf<CiVariableVO>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<CiVariableUpsertForm>(),
  }),
  update: PUT({
    url: "/git-repos/{repoId}/ci-variables/{key}/{namespace}",
    returns: typeOf<CiVariableVO>(),
    path: typeOf<{ repoId: string; key: string; namespace: string }>(),
    body: typeOf<CiVariableUpsertForm>(),
  }),
  remove: DELETE({
    url: "/git-repos/{repoId}/ci-variables/{key}/{namespace}",
    returns: typeOf<void>(),
    path: typeOf<{ repoId: string; key: string; namespace: string }>(),
  }),
  find: GET({
    url: "/git-repos/{repoId}/ci-variables/{key}/{namespace}",
    returns: typeOf<CiVariableVO>(),
    path: typeOf<{ repoId: string; key: string; namespace: string }>(),
    query: typeOf<CiVariableUnmaskQuery>(),
  }),
});

const namespaceTransform = { namespace: (prev: string): string => prev || UNIVERSAL_VAR_NAMESPACE };

export const SystemCiVariablesApi = defineApi({
  list: LIST({
    url: "/system/ci-variables/list",
    returns: typeOf<CiVariableVO[]>(),
    body: typeOf<CiVariableFilter>(),
  }),
  search: SEARCH({
    url: "/system/ci-variables/search",
    returns: typeOf<Page<CiVariableVO>>(),
    body: typeOf<CiVariableFilter>(),
  }),
  reveal: GET({
    url: "/system/ci-variables/{key}/{namespace}",
    returns: typeOf<CiVariableVO>(),
    path: typeOf<{ key: string; namespace: string }>(),
    query: typeOf<CiVariableUnmaskQuery>(),
    transform: {
      ...namespaceTransform,
      unmasked: (prev?: boolean): boolean => prev ?? true,
    },
  }),
});

export const AdminSystemCiVariablesApi = defineApi({
  upsert: POST({
    url: "/admin/system/ci-variables",
    returns: typeOf<CiVariableVO>(),
    body: typeOf<CiVariableUpsertForm>(),
  }),
  update: PUT({
    url: "/admin/system/ci-variables/{key}/{namespace}",
    returns: typeOf<CiVariableVO>(),
    path: typeOf<{ key: string; namespace: string }>(),
    body: typeOf<CiVariableUpsertForm>(),
    transform: namespaceTransform,
  }),
  remove: DELETE({
    url: "/admin/system/ci-variables/{key}/{namespace}",
    returns: typeOf<void>(),
    path: typeOf<{ key: string; namespace: string }>(),
    transform: namespaceTransform,
  }),
});

// Wire contract: "protected" without the is prefix, autoStopAt as ISO.
interface CiVarNamespaceWireForm {
  projectId: number;
  name: string;
  tier: string;
  protected: boolean;
  requireApproval: boolean;
  autoStopAt: string | null;
  description: string;
}

function toWire(f: CiVarNamespaceUpsertForm): CiVarNamespaceWireForm {
  return {
    projectId: f.projectId,
    name: f.name,
    tier: f.tier ?? "development",
    protected: f.isProtected ?? false,
    requireApproval: f.requireApproval ?? false,
    autoStopAt: f.autoStopAt != null ? new Date(f.autoStopAt).toISOString() : null,
    description: f.description ?? "",
  };
}

export const ProjectCiVarNamespacesApi = defineApi({
  list: LIST({
    url: "/projects/{projectId}/ci-var-namespaces/list",
    returns: typeOf<CiVarNamespaceBriefVO[]>(),
    path: typeOf<{ projectId: number }>(),
    body: typeOf<CiVarNamespaceFilter>(),
  }),
  search: SEARCH({
    url: "/projects/{projectId}/ci-var-namespaces/search",
    returns: typeOf<Page<CiVarNamespaceBriefVO>>(),
    path: typeOf<{ projectId: number }>(),
    body: typeOf<CiVarNamespaceFilter>(),
  }),
  find: GET({
    url: "/projects/{projectId}/ci-var-namespaces/{name}",
    returns: typeOf<CiVarNamespaceBriefVO>(),
    path: typeOf<{ projectId: number; name: string }>(),
  }),
  remove: DELETE({
    url: "/projects/{projectId}/ci-var-namespaces/{name}",
    returns: typeOf<void>(),
    path: typeOf<{ projectId: number; name: string }>(),
  }),
  create: POST({
    url: "/projects/{projectId}/ci-var-namespaces",
    returns: typeOf<CiVarNamespaceBriefVO>(),
    path: typeOf<{ projectId: number }>(),
    body: toWire,
  }),
  update: PUT({
    url: "/projects/{projectId}/ci-var-namespaces/{name}",
    returns: typeOf<CiVarNamespaceBriefVO>(),
    path: typeOf<{ projectId: number; name: string }>(),
    body: toWire,
  }),
});
