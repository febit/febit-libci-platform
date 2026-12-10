/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/pipeline keys must stay identical to en-US.ts (guarded by test).
export default {
  pipeline: {
    action: {
      cancel: {
        confirm: "确认取消该流水线？",
        notCancelable: {
          label: "当前状态不可取消",
        },
        tooltip: "取消流水线",
      },
      cancelOrphan: {
        label: "强制取消",
        confirm: {
          message:
            "该流水线的运行状态已丢失，无法按常规方式取消。强制取消将立即结束这条流水线及其中未完成的阶段和作业。",
          title: "运行状态已丢失",
        },
      },
      rerun: {
        confirm: "确认重跑该流水线？",
        notRerunnable: {
          label: "仅成功、失败或已取消的流水线可重跑",
        },
        tooltip: "重跑",
      },
      trigger: {
        label: "触发流水线",
      },
      view: {
        label: "查看流水线 #{iid}",
        tooltip: "查看详情",
      },
    },
    hint: {
      trigger: "将触发 {ref} · {sha} 的流水线",
      triggerLatest: "将触发 {ref} 最新提交",
    },
    props: {
      commitSha: {
        label: "锁定",
      },
      completedAt: {
        label: "完成时间",
      },
      entry: {
        label: "入口",
        placeholder: "覆盖默认入口",
        placeholderDefault: "留空使用默认入口 {entry}",
      },
      varNamespace: {
        label: "命名空间",
        defaultOption: "默认",
      },
      failureReason: {
        label: "失败原因",
      },
      gitRepoId: {
        label: "仓库 ID",
      },
      id: {
        label: "全局 ID",
      },
      iid: {
        label: "序号",
      },
      manualWaiting: {
        desc: "{n} 个作业等待手动确认",
      },
      projectId: {
        label: "项目 ID",
      },
      ref: {
        label: "分支 / 标签",
        placeholder: "如 main、refs/tags/v1.0",
      },
      gitRepo: {
        placeholder: "请选择仓库",
      },
      source: {
        label: "来源",
      },
      startedAt: {
        label: "开始时间",
      },
      summaryPrefix: {
        label: "流水线：",
      },
      triggerGitRepo: {
        label: "目标仓库",
      },
      triggeredBy: {
        prefix: "触发人",
      },
      updatedAt: {
        label: "更新时间",
      },
      variables: {
        label: "变量",
        name: {
          placeholder: "如 NPM_TOKEN",
        },
        value: {
          placeholder: "如 secret-value",
        },
      },
    },
  },
};
