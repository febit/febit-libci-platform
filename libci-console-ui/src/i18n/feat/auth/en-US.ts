/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/auth keys must stay identical to zh-CN.ts (guarded by test).
export default {
  auth: {
    brandSub: "Continuous Integration & Delivery Platform",
    devEnv: "Development environment",
    devEnvHint: "Sign in with the demo account. No password required.",
    goLogin: "Sign in",
    loginRequired: "Please sign in first",
    mfa: {
      back: "Back",
      title: "Two-step verification",
      hint: "Open your authenticator app and enter the current 6-digit code.",
      submit: "Verify and sign in",
      subtitle: "Welcome back, {name}",
    },
    props: {
      password: {
        label: "Password",
        placeholder: "Enter password",
      },
      quickLogin: {
        label: "Quick sign in (simulated token)",
        placeholder: "Enter a login name",
      },
      username: {
        placeholder: "Enter username",
      },
    },
    remember: "Remember me",
    sessionExpired: "Session expired. Sign in again.",
    subtitle: "Sign in with your platform account",
    welcomeBack: "Welcome back, {name}",
  },
};
