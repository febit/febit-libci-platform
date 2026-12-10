/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/projectOps keys must stay identical to en-US.ts (guarded by test).
export default {
  projectJobs: {
    action: {
      viewLog: {
        label: "查看日志",
      },
      viewVisual: {
        label: "可视化表单",
      },
    },
    section: {
      context: {
        label: "归属",
      },
      execution: {
        label: "执行",
      },
      historyAttempts: {
        label: "历史尝试",
      },
      log: {
        label: "日志",
      },
      overview: {
        label: "概览",
      },
      thisExecution: {
        label: "执行详情",
      },
      timeline: {
        label: "时间线",
      },
    },
    tab: {
      detail: "详情",
      info: "概览",
      spec: "定义",
      vars: "变量",
    },
  },
  projectMembers: {
    desc: "管理项目成员及其角色。",
    empty: {
      none: "暂无成员",
      noMatch: "未找到匹配的成员，试试调整角色筛选。",
    },
  },
  projectPipeline: {
    title: "流水线 #{iid}",
  },
  projectPipelines: {
    action: {
      expand: {
        label: "详情",
      },
    },
    feedback: {
      action: {
        view: {
          label: "前往查看",
        },
      },
      rerun: {
        desc: "新的运行已创建，可前往查看。",
        title: "流水线已重跑",
      },
      triggered: {
        desc: "流水线 #{iid} 已创建，可前往查看运行状态。",
        title: "流水线已触发",
      },
    },
  },
  projectRunners: {
    desc: "管理各级 Runner。",
  },
  projectVariables: {
    desc: "统一管理各级 CI 变量。",
  },
  projectWebhook: {
    section: {
      credentials: "凭据",
      events: "最近事件",
    },
    test: {
      preview: {
        exclude: {
          desc: "该分支/标签符合排除规则，不会触发流水线。",
        },
        include: {
          desc: "这条引用符合包含规则，可触发流水线。",
        },
        invalid: {
          desc: "正则无效，保存会被拒绝",
        },
        loading: "正在计算…",
        none: {
          desc: "不命中任何规则（未设置包含条件时放行）",
        },
        placeholder: "如 refs/heads/main",
      },
    },
    title: "Webhook 集成",
  },
  projectCiSettings: {
    feedback: {
      removed: {
        title: "配置项已删除",
      },
    },
    section: {
      autoStrategy: "自动化策略",
      pathDepth: "路径与深度",
      protectedRefs: "引用策略",
      timeoutKeep: "超时与保留",
    },
  },
  ciVarNamespaces: {
    action: {
      create: {
        label: "新建",
        title: "新建命名空间",
      },
      edit: {
        title: "编辑命名空间",
      },
    },
    desc: "管理项目命名空间。",
    feedback: {
      created: {
        title: "命名空间已创建",
      },
      deleted: {
        title: "命名空间「{name}」已删除",
      },
      updated: {
        title: "命名空间已更新",
      },
    },
  },
  job: {
    label: {
      withId: "作业 #{id}",
    },
  },
  jobSpecView: {
    hint: {
      blockPipeline: "会阻断流水线",
      membersOnly: "仅团队成员",
      noArtifacts: "无产物",
    },
  },
};
