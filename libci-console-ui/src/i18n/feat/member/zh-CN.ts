/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/member keys must stay identical to en-US.ts (guarded by test).
export default {
  member: {
    action: {
      add: {
        label: "邀请",
        title: "邀请成员",
      },
      batchRemove: {
        confirm: "确认批量移除所选成员？",
        disabled: {
          tooltip: "请先勾选要移除的成员",
        },
        label: "批量移除",
      },
      remove: {
        confirm: "确认移除成员「{account}」？",
      },
    },
    empty: {
      noMatch: "未找到匹配的成员",
    },
    feedback: {
      added: {
        title: "成员已添加",
      },
      batchRemoved: {
        title: "已移除所选成员",
      },
      removed: {
        title: "成员已移除",
      },
      roleUpdated: {
        title: "成员角色已更新",
      },
    },
    filters: {
      roles: {
        placeholder: "请选择角色",
      },
    },
    title: "成员管理 · {name}",
  },
};
