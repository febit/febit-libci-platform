/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/pipeline keys must stay identical to en-US.ts (guarded by test).
export default {
  pipelineAdminList: {
    action: {
      advance: {
        confirm: "确认推进该流水线？将按当前状态执行下一步。",
        label: "手动推进",
        notNeeded: {
          label: "当前状态无法推进",
        },
      },
    },
    desc: "跨项目检索流水线。",
    feedback: {
      advanced: {
        message: "已推进流水线。",
      },
      canceled: {
        message: "已取消该流水线。",
      },
      forceCanceled: {
        message: "已强制取消该孤儿流水线。",
      },
      rerun: {
        message: "已提交重跑，正在生成新的流水线执行。",
      },
    },
    filters: {
      status: {
        placeholder: "请选择流水线状态",
      },
    },
    title: "流水线",
  },
};
