/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/job keys must stay identical to en-US.ts (guarded by test).
export default {
  jobAdminList: {
    action: {
      inspect: {
        label: "查看详情",
        tooltip: "查看作业详情",
      },
    },
    desc: "跨项目检索作业。",
    drawer: {
      title: "作业详情 · {name}",
    },
    filters: {
      more: {
        label: "更多筛选",
      },
      jobPlanId: {
        placeholder: "作业计划 ID",
      },
      pipelinePlanId: {
        placeholder: "流水线计划 ID",
      },
    },
    title: "作业",
  },
};
