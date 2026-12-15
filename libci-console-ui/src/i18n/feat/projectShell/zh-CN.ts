/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/projectShell keys must stay identical to en-US.ts (guarded by test).
export default {
  project: {
    desc: "管理所有空间中的项目。",
    empty: {
      none: "暂无项目",
      noMatch: "未找到匹配的项目。",
    },
    filters: {
      space: {
        placeholder: "请选择空间",
      },
      visibility: {
        placeholder: "请选择可见性",
      },
    },
    member: {
      label: "成员",
    },
    status: {
      disabled: {
        tooltip: "路径需与项目全路径一致（忽略首尾空格）",
      },
      pathMismatch: {
        desc: "全路径不匹配",
      },
    },
  },
  projectEdit: {
    action: {
      savePath: {
        label: "保存路径",
      },
      saveVisibility: {
        label: "保存可见性",
      },
    },
    feedback: {
      pathUpdated: {
        title: "路径已更新",
      },
      updated: {
        title: "项目已更新",
      },
      visibilityUpdated: {
        title: "可见性已更新",
      },
    },
    tab: {
      basic: "基本信息",
      visibility: "项目属性",
    },
    title: "编辑项目 · {name}",
  },
  projectHome: {
    archivedBanner: "该项目已归档。您可以查看项目、修改基本信息或删除项目，但不能修改其他设置。",
    action: {
      viewAll: {
        label: "查看全部",
      },
    },
    activityCount: "条活动",
    activityHeatmap: "活跃度",
    activityWindow: "近 5 个月",
    notFound: "项目不存在，或已经迁移其他路径",
    notFoundTitle: "无法打开项目",
    recentActivity: "最近活动",
    recentCommits: "最近提交",
    recentEmpty: "暂无提交记录",
    runCount: "该提交共运行 {n} 次",
    title: "项目 · {name}",
  },
  projectActivities: {
    action: {
      view: {
        label: "查看",
      },
    },
    desc: "项目内操作的审计轨迹。",
    empty: {
      none: "暂无活动记录",
      noMatch: "未找到匹配的活动记录。",
    },
    setting: "设置",
    title: "活动日志",
  },
  projectIntegrations: {
    action: {
      add: {
        label: "新增集成",
      },
      create: {
        label: "新增集成",
      },
    },
    autoConfig: {
      action: {
        apply: {
          label: "确认并应用",
        },
        auth: {
          label: "授权并继续",
        },
        recheck: {
          label: "重新查询",
        },
      },
      auth: {
        granted: "Gitea 授权完成。",
        need: "需完成 Gitea 授权以配置该仓库的 Webhook。",
        popupBlocked: "授权窗口被浏览器拦截，请允许弹窗后重试。",
        timeout: "授权未完成，请重新授权。",
        unsupported: "当前浏览器不支持授权回传，请使用手动配置。",
      },
      desc: "自动配置当前仓库的 Webhook。",
      done: {
        desc: "Webhook 已生效，推送事件将触发流水线。",
        title: "配置已生效",
      },
      label: "自动配置",
      step: {
        apply: "应用",
        auth: "授权",
        inspect: "查看现状",
      },
      plan: {
        create: {
          desc: "Gitea 侧没有指向该地址的 Webhook。",
          title: "将新建 Webhook",
        },
        update: {
          desc: "Gitea 侧已有指向该地址的 Webhook。",
          title: "将覆盖更新 Webhook",
        },
      },
      query: {
        none: "Gitea 侧暂无 Webhook。",
        title: "Gitea 侧现有 Webhook",
      },
      querying: "正在读取 Gitea 侧的 Webhook…",
      target: "地址 {url} · 事件 push",
      title: "自动配置 Webhook",
    },
    empty: {
      desc: "创建后还需完成 Webhook 配置，事件才会触发流水线。",
      none: "该仓库还没有 Webhook 集成",
    },
  },
  projectSettings: {
    action: {
      delete: {
        tooltip: "需要删除权限。",
      },
    },
    lifecycle: {
      title: {
        archive: "归档项目",
        delete: "删除项目",
      },
      desc: {
        archive: "归档将停用触发并吊销凭据，项目数据保留。",
        delete: "删除将终止入口并软删项目，数据保留。",
      },
      intro: "请逐项核对；确认后将执行所选操作。",
      checking: "正在核对…",
      progress: "已完成 {done}/{total} 项",
      check: {
        repos: {
          title: "Git 仓库",
          action: "吊销凭据 · 停用订阅",
          empty: "暂无仓库",
        },
        runners: {
          title: "Runner",
          action: "注销",
          archiveAction: "不受影响",
          empty: "暂无 Runner",
        },
        identity: {
          title: "身份与集成",
          action: "封禁外部身份",
          credentials: "项目与仓库凭据",
          subscriptions: "Git 订阅与 Bot",
        },
      },
      task: {
        title: "处置清单",
        prepare: "确认清理项",
        ready: "清理项已确认，可执行{action}",
        close: "关闭",
        pending: "待确认",
        running: "确认中",
        done: "已确认",
        failed: "确认失败",
        finalArchive: {
          pending: "待归档",
          running: "归档中",
          done: "已归档",
          failed: "归档失败",
        },
        finalDelete: {
          pending: "待删除",
          running: "删除中",
          done: "已删除",
          failed: "删除失败",
        },
      },
      failure: {
        title: "操作未完成",
        message: "「{step}」失败。",
        refresh: "重试",
        reconfirm: "重新确认",
      },
      preflight: {
        title: "核对失败",
        message: "部分前置数据未能加载，请重试后再确认。",
        retry: "重新核对",
      },
    },
    desc: "管理项目设置。",
    feedback: {
      pathMismatch: {
        title: "全路径不匹配",
      },
      savedBasic: {
        title: "项目已更新",
      },
      savedPath: {
        title: "项目路径已更新",
      },
      savedVisibility: {
        title: "可见性已更新",
      },
    },
    navAria: "设置分类",
    page: {
      title: "项目设置",
    },
    section: {
      archive: "生命周期",
      avatar: "展示设置",
      danger: {
        desc: "危险操作，请谨慎。",
        title: "危险区",
      },
      general: {
        desc: "项目基础信息。",
        title: "常规",
      },
    },
    title: "项目设置 · {name}",
  },
};
