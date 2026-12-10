/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/space keys must stay identical to en-US.ts (guarded by test).
export default {
  space: {
    createChild: "+空间",
    createProject: "+项目",
    createSpace: "新建",
    desc: "管理平台内全部项目空间。",
    empty: {
      none: "暂无空间",
      noMatch: "未找到匹配的空间。",
    },
    filters: {
      visibility: {
        placeholder: "请选择可见性",
      },
    },
    member: {
      label: "成员",
    },
    move: {
      label: "移动",
      title: "移动空间",
      current: "当前空间",
      hintTo: "将移动「{space}」到「{target}」下",
      targetParent: "目标父空间",
      feedback: {
        moved: {
          title: "空间已移动",
        },
      },
    },
    delete: {
      label: "删除",
      title: "删除空间",
      confirm: "仅删除当前空间，不会删除子空间；含项目或子空间时无法删除，且不可恢复。",
      feedback: {
        deleted: {
          title: "空间已删除",
        },
      },
    },
    title: "项目空间",
  },
  spaceEdit: {
    feedback: {
      updated: {
        title: "空间已更新",
      },
    },
    title: "编辑空间设置",
  },
  spaceMembers: {
    empty: {
      none: "暂无成员",
    },
  },
};
