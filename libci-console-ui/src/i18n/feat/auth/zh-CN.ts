/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/auth keys must stay identical to en-US.ts (guarded by test).
export default {
  auth: {
    brandSub: "持续集成与交付平台",
    devEnv: "开发环境",
    devEnvHint: "体验账号登录，无需密码",
    goLogin: "去登录",
    loginRequired: "请先登录",
    mfa: {
      back: "返回上一步",
      title: "两步验证",
      hint: "打开身份验证器 App，输入当前 6 位验证码。",
      submit: "验证并登录",
      subtitle: "欢迎回来，{name}",
    },
    props: {
      password: {
        label: "密码",
        placeholder: "请输入密码",
      },
      quickLogin: {
        label: "快速登录（模拟令牌）",
        placeholder: "请输入登录名",
      },
      username: {
        placeholder: "请输入用户名",
      },
    },
    remember: "记住我",
    sessionExpired: "登录已失效，请重新登录。",
    subtitle: "使用平台账号登录",
    welcomeBack: "欢迎回来，{name}",
  },
};
