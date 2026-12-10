/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/ciVarNamespace keys must stay identical to en-US.ts (guarded by test).
export default {
  ciVarNamespace: {
    action: {
      create: {
        label: "创建命名空间",
      },
      delete: {
        confirm: "确认删除命名空间「{name}」？",
      },
      save: {
        label: "保存修改",
      },
    },
    props: {
      autoStopAt: {
        placeholder: "选择停用时间",
      },
      isProtected: {
        hint: "当前版本不按此限制部署分支或标签。",
        label: "受保护",
      },
      name: {
        label: "命名空间名称",
        placeholder: "请输入命名空间名称",
      },
      requireApproval: {
        hint: "当前版本不触发部署审批。",
        label: "需审批",
      },
    },
  },
};
