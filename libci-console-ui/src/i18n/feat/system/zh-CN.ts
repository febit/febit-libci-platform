/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/system keys must stay identical to en-US.ts (guarded by test).
export default {
  gitInstance: {
    desc: "注册并治理托管 Git 实例。",
    empty: {
      noMatch: "未找到匹配的 Git 实例。",
      none: "暂无注册的 Git 实例",
    },
    filters: {
      enabled: {
        placeholder: "请选择启用状态",
      },
      kind: {
        placeholder: "请选择类型",
      },
    },
    title: "Git 实例",
    quickLinkConfig: {
      readiness: {
        app: "应用：{clientId}",
        missing: "未配置",
        owner: "令牌所有者：{owner}",
        prefix: "前缀：{prefix}",
        title: "前置配置",
      },
      section: {
        hint: "配置并启用快捷关联后，可在项目中关联 Git 仓库。",
        oauth: "应用授权",
        admin: "管理凭据",
        adminTokenHint: "需具备 write:admin 权限，用于管理 Bot 账号。",
        gitlabScopeHint: "在 GitLab OAuth 应用中授予 api 与 read_user 权限。",
        bot: "Bot 配置",
        botImmutableHint: "Bot 命名配置提交后不可修改。",
      },
    },
  },
  gitInstanceCreate: {
    feedback: {
      connected: {
        title: "Git 实例已接入",
      },
    },
    title: "接入 Git 实例",
  },
  gitInstanceEdit: {
    accessTitle: "访问地址",
    action: {
      finish: {
        label: "完成配置",
      },
      saveNext: {
        label: "保存并继续",
      },
    },
    hint: {
      afterCreate: "实例已创建。补全访问地址与授权配置。",
    },
    tab: {
      admin: "管理凭据",
      basic: "基本信息",
      oauth: "应用授权",
      quickLink: "快捷关联",
    },
    feedback: {
      readyToEnable: {
        title: "已保存，前置配置已就绪",
      },
      savedNext: {
        title: "已保存，继续配置{next}",
      },
      updated: {
        title: "Git 实例已更新",
      },
    },
    title: "编辑 Git 实例 · {slug}",
  },
  systemInfo: {
    title: "系统信息",
    desc: "平台运行态与依赖组件状态。",
    export: "导出",
    empty: "系统未返回任何信息。",
    hidden: "已隐藏",
    notPresent: "—",
    sensitive: "敏感",
    category: {
      "application": "应用概览",
      "runtime-jvm": "运行时 / JVM",
      "runtime-memory": "运行时 / 内存",
      "runtime-threads": "运行时 / 线程与 GC",
      "runtime-cpu": "运行时 / CPU",
      "os-system": "操作系统 / 系统",
      "env": "环境变量",
      "sysProps": "系统属性",
      "middleware-postgres": "PostgreSQL",
      "middleware-rabbitmq": "RabbitMQ",
      "rabbitmq-listeners": "RabbitMQ / 监听器",
      "middleware-etcd": "etcd",
      "middleware-redis": "Redis",
      "eventbus": "事件总线",
      "business-tokens": "业务 / 令牌",
      "business-local-storage": "业务 / 本地存储",
      "business-job-trace": "业务 / 作业追踪",
      "business-avatars": "业务 / 头像",
      "business-webhook-retry": "业务 / Webhook 重试",
      "business-lifecycle": "业务 / 生命周期",
      "framework-core": "框架与依赖 / 核心",
      "framework-deps": "框架与依赖 / 依赖",
      "framework-febit": "框架与依赖 / febit",
      "classpath": "类路径",
    },
    connectivity: {
      OK: "正常",
      DEGRADED: "降级",
      UNREACHABLE: "不可达",
    },
    filters: {
      entries: {
        placeholder: "筛选条目",
      },
      keys: {
        placeholder: "筛选键",
      },
    },
  },
  systemRunner: {
    desc: "管理全局 Runner。",
    title: "系统 Runner",
  },
  systemVariable: {
    desc: "维护系统级 CI 变量。",
    title: "系统变量",
  },
};
