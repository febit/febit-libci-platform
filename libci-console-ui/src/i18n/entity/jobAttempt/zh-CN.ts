/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/jobAttempt keys must stay identical to en-US.ts (guarded by test).
export default {
  jobAttempt: {
    props: {
      attempt: {
        label: "尝试序号",
      },
      completedAt: {
        label: "完成时间",
      },
      duration: {
        label: "耗时",
      },
      exitCode: {
        label: "退出码",
      },
      failureReason: {
        label: "失败原因",
      },
      manualConfirmedAt: {
        label: "手动确认时间",
      },
      manualConfirmedBy: {
        desc: "手动确认人：{user}",
        label: "手动确认人",
      },
      runner: {
        label: "Runner",
      },
      scheduledAt: {
        label: "调度时间",
      },
      startedAt: {
        label: "开始时间",
      },
      status: {
        label: "状态",
      },
    },
  },
};
