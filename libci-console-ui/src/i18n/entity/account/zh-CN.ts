/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/account keys must stay identical to en-US.ts (guarded by test).
export default {
  account: {
    action: {
      batchDelete: {
        confirm: "确认批量删除所选账号？",
        label: "批量删除（{count}）",
      },
      changePassword: {
        confirm: "确认修改密码",
        label: "修改密码",
        title: "修改密码",
      },
      create: {
        label: "新建",
      },
      deactivate: {
        confirm: "确认注销账号「{username}」？注销后该账号将无法登录，用户名会保留，可随时恢复。",
        label: "注销",
      },
      delete: {
        confirm: "确认删除账号「{username}」？",
      },
      disable: {
        confirm: "确认停用账号「{username}」？停用后该账号将无法登录。",
        label: "停用",
      },
      enable: {
        confirm: "确认启用账号「{username}」？",
        label: "启用",
      },
      grant: {
        label: "授权",
      },
      resetMfa: {
        confirm: "确认重置账号「{username}」的两步验证？重置后该账号下次登录可重新绑定。",
        label: "重置两步验证",
      },
      resetPassword: {
        label: "重置密码",
      },
    },
    feedback: {
      batchDeleted: {
        title: "已删除 {count} 个账号",
      },
      deactivated: {
        title: "账号已注销",
      },
      deleted: {
        title: "账号已删除",
      },
      disabled: {
        title: "账号已停用",
      },
      enabled: {
        title: "账号已启用",
      },
      mfaReset: {
        title: "两步验证已重置",
      },
      passwordChanged: {
        title: "密码已修改",
      },
      updated: {
        title: "账号已更新",
      },
    },
    props: {
      confirmPassword: {
        label: "确认新密码",
        placeholder: "请再次输入新密码",
      },
      displayName: {
        label: "显示名称",
        placeholder: "请输入显示名称",
      },
      kind: {
        label: "类型",
      },
      lastLoginAt: {
        label: "上次登录",
      },
      lastLoginIp: {
        label: "上次登录 IP",
      },
      newPassword: {
        label: "新密码",
        placeholder: "请输入新密码",
      },
      oldPassword: {
        label: "原密码",
        placeholder: "请输入原密码",
      },
      password: {
        label: "初始密码",
        placeholder: "请输入初始密码",
      },
      username: {
        placeholder: "请输入用户名",
      },
    },
  },
};
