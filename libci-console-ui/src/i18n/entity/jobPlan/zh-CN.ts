/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/jobPlan keys must stay identical to en-US.ts (guarded by test).
export default {
  jobPlan: {
    empty: {
      noUpstreamDownstream: "无上下游依赖",
      noVars: "暂无变量",
    },
    feedback: {
      loadDepsFailed: {
        desc: "无法加载依赖数据",
      },
    },
    hint: {
      sensitiveHidden: "脱敏与文件变量仅显示变量名。",
    },
    props: {
      alias: {
        label: "别名",
      },
      dependedBy: {
        label: "{job} 依赖此作业",
      },
      dependsOn: {
        label: "依赖 {job}",
      },
      runRange: {
        label: "{startedAt} ~ {completedAt}",
      },
    },
    status: {
      loadingDeps: {
        label: "加载依赖数据…",
      },
    },
  },
};
