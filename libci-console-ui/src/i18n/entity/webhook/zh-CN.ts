/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/webhook keys must stay identical to en-US.ts (guarded by test).
export default {
  webhook: {
    action: {
      addRef: {
        label: "添加规则",
      },
      copyAll: {
        label: "复制 URL 和令牌",
      },
      disable: {
        confirm: "停用该集成？停用后投递会被忽略，不再触发流水线。",
        label: "停用",
      },
      edit: {
        tooltip: "编辑配置",
      },
      enable: {
        label: "启用",
      },
      remove: {
        confirm: "删除后，该集成接收的事件不再触发流水线。确认删除？",
        label: "删除",
      },
      rotate: {
        confirm: "轮换令牌将使当前令牌立即失效。请同步更新 Git 平台上的 Webhook 配置。确认继续？",
        label: "轮换令牌",
      },
      save: {
        label: "保存配置",
      },
      test: {
        label: "测试",
      },
    },
    feedback: {
      disabled: {
        title: "集成已停用",
      },
      enabled: {
        title: "集成已启用",
      },
      removed: {
        title: "集成已删除",
      },
      saved: {
        title: "Webhook 配置已保存",
      },
      tokenRotated: {
        title: "令牌已轮换，请更新 Git 平台上的 Webhook 配置",
      },
    },
    props: {
      enabled: {
        label: "启用",
      },
      eventOptions: {
        mergeRequest: {
          label: "合并请求",
        },
        push: {
          label: "分支推送",
        },
        tag: {
          label: "标签推送",
        },
        tagRemoved: {
          label: "标签删除",
        },
      },
      events: {
        label: "订阅事件",
      },
      name: {
        default: "默认",
        label: "配置名称",
        placeholder: "留空表示默认",
      },
      refs: {
        any: {
          label: "不限",
        },
        label: "分支 & 标签",
        placeholder: "refs/heads/main",
      },
      refsExclude: {
        label: "排除",
      },
      refsInclude: {
        label: "包含",
      },
      token: {
        hint: "令牌仅展示一次，请立即复制并更新 Git 平台配置。",
        label: "令牌",
      },
      url: {
        label: "地址",
      },
    },
    status: {
      stopped: {
        desc: "Webhook 已停用，事件不再触发流水线。",
      },
    },
  },
};
