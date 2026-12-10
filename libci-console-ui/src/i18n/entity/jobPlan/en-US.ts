/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/jobPlan keys must stay identical to zh-CN.ts (guarded by test).
export default {
  jobPlan: {
    empty: {
      noUpstreamDownstream: "No upstream or downstream dependencies",
      noVars: "No variables",
    },
    feedback: {
      loadDepsFailed: {
        desc: "Failed to load dependency data",
      },
    },
    hint: {
      sensitiveHidden: "Masked and file variables show only their key.",
    },
    props: {
      alias: {
        label: "Alias",
      },
      dependedBy: {
        label: "Required by {job}",
      },
      dependsOn: {
        label: "Depends on {job}",
      },
      runRange: {
        label: "{startedAt} ~ {completedAt}",
      },
    },
    status: {
      loadingDeps: {
        label: "Loading dependency data…",
      },
    },
  },
};
