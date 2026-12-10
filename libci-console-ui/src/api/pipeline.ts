/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type {
  CompiledProfileVO,
  JobPlanVO,
  JobVO,
  KeysetPage,
  LimitQuery,
  PageSizeQuery,
  PipelineAdminFilter,
  PipelineAdminVO,
  PipelineFilter,
  PipelinePlanBriefVO,
  PipelinePlanExplanation,
  PipelinePlanFilter,
  PipelinePlanRawVO,
  PipelinePlanVO,
  PipelineStateVO,
  PipelineStatsQuery,
  PipelineStatsVO,
  PipelineStub,
  PipelineTriggerForm,
  PipelineVO,
} from "@/api/schema";
import type { Page } from "@/shared/contract";

import { defineApi, GET, LIST, numericId, POST, SEARCH, typeOf } from "@/shared/http/dsl";

const idTransform = { id: numericId };

/** UI keeps repo ids as strings (selectors / route params); the wire form stays numeric. */
export type PipelineTriggerUiForm = Omit<PipelineTriggerForm, "gitRepoId"> & { gitRepoId: string | number };

function triggerWire(f: PipelineTriggerUiForm): PipelineTriggerForm {
  return { ...f, gitRepoId: numericId(f.gitRepoId) };
}

export const PipelinesApi = defineApi({
  search: SEARCH({
    url: "/pipelines/search",
    returns: typeOf<Page<PipelineVO>>(),
    body: typeOf<PipelineFilter>(),
  }),
  recent: LIST({
    url: "/pipelines/recent",
    returns: typeOf<PipelineVO[]>(),
    body: typeOf<PipelineFilter>(),
  }),
  find: GET({
    url: "/pipelines/{id}",
    returns: typeOf<PipelineVO>(),
    path: typeOf<{ id: string | number }>(),
    transform: idTransform,
  }),
  state: GET({
    url: "/pipelines/{id}/state",
    returns: typeOf<PipelineStateVO>(),
    path: typeOf<{ id: string | number }>(),
    transform: idTransform,
  }),
  jobs: GET({
    url: "/pipelines/{id}/jobs",
    returns: typeOf<JobVO[]>(),
    path: typeOf<{ id: string | number }>(),
    transform: idTransform,
  }),
  plan: GET({
    url: "/pipelines/{id}/plan",
    returns: typeOf<PipelinePlanVO>(),
    path: typeOf<{ id: string | number }>(),
    transform: idTransform,
  }),
  cancel: POST({
    url: "/pipelines/{id}/cancel",
    returns: typeOf<void>(),
    path: typeOf<{ id: string | number }>(),
    transform: idTransform,
  }),
  cancelOrphan: POST({
    url: "/pipelines/{id}/cancel-orphan",
    returns: typeOf<void>(),
    path: typeOf<{ id: string | number }>(),
    transform: idTransform,
  }),
  rerun: POST({
    url: "/pipelines/{id}/rerun",
    returns: typeOf<PipelineStub>(),
    path: typeOf<{ id: string | number }>(),
    transform: idTransform,
  }),
  trigger: POST({
    url: "/pipelines/trigger",
    returns: typeOf<PipelineVO>(),
    body: triggerWire,
  }),
});

export const ProjectPipelinesApi = defineApi({
  list: LIST({
    url: "/projects/{projectId}/pipelines/list",
    returns: typeOf<PipelineVO[]>(),
    path: typeOf<{ projectId: number }>(),
    body: typeOf<PipelineFilter>(),
    query: typeOf<LimitQuery>(),
  }),
  stats: GET({
    url: "/projects/{projectId}/pipelines/stats",
    returns: typeOf<PipelineStatsVO>(),
    path: typeOf<{ projectId: number }>(),
    query: typeOf<PipelineStatsQuery>(),
  }),
});

export const PipelinePlansApi = defineApi({
  get: GET({
    url: "/pipeline-plans/{id}",
    returns: typeOf<PipelinePlanVO>(),
    path: typeOf<{ id: number }>(),
  }),
  jobs: GET({
    url: "/pipeline-plans/{id}/jobs",
    returns: typeOf<JobPlanVO[]>(),
    path: typeOf<{ id: number }>(),
  }),
  search: SEARCH({
    url: "/pipeline-plans/search",
    returns: typeOf<Page<PipelinePlanBriefVO>>(),
    body: typeOf<PipelinePlanFilter>(),
  }),
  explainDocument: POST({
    url: "/pipeline-plans/explain/document",
    returns: typeOf<PipelinePlanExplanation>(),
    body: triggerWire,
  }),
  explainCompiled: POST({
    url: "/pipeline-plans/explain/compiled",
    returns: typeOf<CompiledProfileVO>(),
    body: triggerWire,
  }),
  explainPlan: POST({
    url: "/pipeline-plans/explain/plan",
    returns: typeOf<PipelinePlanRawVO>(),
    body: triggerWire,
  }),
});

export const AdminPipelinesApi = defineApi({
  search: SEARCH({
    url: "/admin/pipelines/search",
    returns: typeOf<KeysetPage<PipelineAdminVO>>(),
    query: typeOf<PageSizeQuery>(),
    body: typeOf<PipelineAdminFilter>(),
  }),
  advance: POST({
    url: "/admin/pipelines/{pipelineId}/advance",
    returns: typeOf<void>(),
    path: typeOf<{ pipelineId: number }>(),
  }),
  cancel: POST({
    url: "/admin/pipelines/{pipelineId}/cancel",
    returns: typeOf<void>(),
    path: typeOf<{ pipelineId: number }>(),
  }),
  cancelOrphan: POST({
    url: "/admin/pipelines/{pipelineId}/cancel-orphan",
    returns: typeOf<void>(),
    path: typeOf<{ pipelineId: number }>(),
  }),
  rerun: POST({
    url: "/admin/pipelines/{pipelineId}/rerun",
    returns: typeOf<PipelineStub>(),
    path: typeOf<{ pipelineId: number }>(),
  }),
});
