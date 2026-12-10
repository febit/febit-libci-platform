/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/job keys must stay identical to en-US.ts (guarded by test).
export default {
  job: {
    action: {
      cancel: {
        confirm: "确认取消？",
        tooltip: "仅等待或运行中的作业可取消",
      },
      manual: {
        hint: "确认后作业进入调度，拒绝后作业取消",
      },
      retry: {
        confirm: "确认重试？",
        pipelineNotRetryable: {
          tooltip: "仅运行中、失败或已取消的流水线可重试",
        },
        tooltip: "仅失败或已取消的作业可重试",
      },
      run: {
        confirm: "放行该作业？",
      },
      reject: {
        confirm: "拒绝运行该作业？效果与取消相同，下游作业不会继续。",
      },
    },
    empty: {
      none: "暂无作业",
      noMatch: "未找到匹配的作业。",
    },
    feedback: {
      cancel: {
        success: "已取消该作业。",
      },
      reject: {
        success: "已拒绝执行该作业。",
      },
      retry: {
        success: "已提交重试，正在生成新的运行记录。",
      },
      run: {
        success: "已提交运行，作业即将开始。",
      },
    },
    filters: {
      gitRepo: {
        placeholder: "不限",
      },
    },
    lifecycle: {
      create: {
        label: "初始化",
      },
      result: {
        label: "结束",
      },
      running: {
        label: "运行",
      },
      scheduled: {
        label: "调度",
      },
    },
    props: {
      commit: {
        label: "提交",
      },
      gitRepo: {
        label: "代码仓库",
      },
      id: {
        label: "作业 ID",
      },
      iid: {
        label: "序号",
      },
      included: {
        label: "包含",
      },
      name: {
        label: "名称",
      },
      pipeline: {
        label: "流水线",
      },
      pipelinePlan: {
        label: "流水线方案",
      },
      project: {
        label: "项目",
      },
      queuedDuration: {
        label: "{duration}",
      },
      retryCount: {
        label: "第 {n} 次尝试",
      },
      stage: {
        label: "阶段",
      },
    },
    status: {
      manualConfirm: {
        label: "需要手动确认",
      },
      noAttempt: {
        label: "无尝试记录",
      },
      queued: {
        label: "排队 {duration}",
      },
      waitManualConfirm: {
        label: "等待手动确认",
      },
      waitingRunner: {
        label: "等待 Runner 分配",
      },
    },
  },
};
