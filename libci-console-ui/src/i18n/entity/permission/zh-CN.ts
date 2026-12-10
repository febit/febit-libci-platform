/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/permission keys must stay identical to en-US.ts (guarded by test).
export default {
  permission: {
    action: {
      batchRemove: {
        label: "批量移除（{count}）",
      },
      remove: {
        confirm: "确认移除账号 {username} 的权限「{code}」？",
      },
    },
    feedback: {
      batchRemoved: {
        title: "已移除 {count} 项授权",
      },
      batchPartiallyRemoved: {
        title: "已移除 {removed} 项，失败 {failed} 项，请刷新后重试",
      },
      removed: {
        title: "已移除授权",
      },
    },
  },
};
