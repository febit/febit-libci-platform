/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/ciSettings keys must stay identical to en-US.ts (guarded by test).
export default {
  ciSettings: {
    action: {
      addRef: {
        label: "添加规则",
      },
      delete: {
        confirm: "确认删除该配置项？",
      },
      deleteRef: {
        confirm: "确认删除这条保护规则？",
      },
    },
    props: {
      autoCancel: {
        hint: "当前版本暂不支持自动取消旧流水线。",
        label: "自动取消冗余流水线",
      },
      autoDevops: {
        hint: "当前版本暂不支持自动生成 CI/CD 流水线。",
        label: "启用 Auto DevOps",
      },
      buildTimeout: {
        label: "构建超时（秒）",
        placeholder: "默认 {DEFAULT}",
      },
      configPath: {
        label: "CI 配置文件路径",
        placeholder: "默认 {DEFAULT}",
      },
      defaultBranch: {
        label: "默认分支",
        placeholder: "默认 {DEFAULT}",
      },
      gitDepth: {
        label: "Git 拉取深度",
        placeholder: "默认 {DEFAULT}",
      },
      keepLatestArtifact: {
        hint: "当前版本暂不支持自动清理旧构建产物。",
        label: "保留最新构建产物",
      },
      pattern: {
        placeholder: "如 refs/heads/main",
      },
      sharedEnabled: {
        hint: "允许使用项目组共享的 Runner",
        label: "启用共享 Runner",
      },
    },
  },
};
