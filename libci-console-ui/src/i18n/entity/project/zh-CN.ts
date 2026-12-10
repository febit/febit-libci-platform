/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/project keys must stay identical to en-US.ts (guarded by test).
export default {
  project: {
    action: {
      archive: {
        confirm: {
          message:
            "确认归档「{fullPath}」？项目转为受限状态：基本信息仍可修改，其余配置需先解归档；项目与仓库凭据将被吊销，解归档后需重新签发。",
          title: "归档项目",
        },
        label: "归档",
      },
      copyPath: {
        label: "复制全路径",
      },
      create: {
        label: "新建",
      },
      delete: {
        confirm: {
          label: "确认删除",
          message: "确认删除项目「{fullPath}」？",
          path: {
            hint: "请输入项目全路径以确认。",
          },
          title: "删除项目",
          tooltip: "路径需与项目全路径一致（忽略首尾空格）",
        },
        label: "删除项目",
      },
      editAvatar: {
        label: "编辑头像",
      },
      goMembers: {
        label: "去成员管理",
      },
      setPath: {
        confirm: {
          label: "确认修改",
          message: "确认修改项目「{fullPath}」的路径？旧链接将失效。",
          path: {
            hint: "用于确认目标项目，避免误改。",
          },
          title: "修改项目路径",
          tooltip: "请输入当前路径以确认修改",
        },
        label: "修改路径",
      },
      setVisibility: {
        confirm: "确认将可见性改为「{value}」？",
      },
      unarchive: {
        confirm: {
          message: "确认取消归档「{fullPath}」？项目恢复可写，凭据需重新签发。",
          title: "取消归档项目",
        },
        label: "取消归档",
      },
    },
    feedback: {
      archived: {
        title: "项目已归档",
      },
      deleted: {
        title: "项目已删除",
      },
      unarchived: {
        title: "项目已取消归档",
      },
    },
    props: {
      avatar: {
        desc: "更换后缓存可能延迟刷新。",
      },
      description: {
        hint: "说明项目用途。",
        placeholder: "请输入项目描述",
      },
      name: {
        hint: "用于菜单和项目列表展示。",
        placeholder: "请输入项目名称",
      },
      path: {
        hint: "项目的 URL 路径；修改后旧地址失效。",
        label: "路径",
        placeholder: "如 my-project",
      },
      visibility: {
        desc: "控制谁能查看此项目。",
      },
    },
  },
};
