/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/job keys must stay identical to zh-CN.ts (guarded by test).
export default {
  jobAdminList: {
    action: {
      inspect: {
        label: "View details",
        tooltip: "View job details",
      },
    },
    desc: "Search jobs across all projects.",
    drawer: {
      title: "Job details · {name}",
    },
    filters: {
      more: {
        label: "More filters",
      },
      jobPlanId: {
        placeholder: "Job plan ID",
      },
      pipelinePlanId: {
        placeholder: "Pipeline plan ID",
      },
    },
    title: "Jobs",
  },
};
