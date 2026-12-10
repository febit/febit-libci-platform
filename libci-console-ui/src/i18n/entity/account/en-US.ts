/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/account keys must stay identical to zh-CN.ts (guarded by test).
export default {
  account: {
    action: {
      batchDelete: {
        confirm: "Batch-delete the selected accounts?",
        label: "Batch Delete ({count})",
      },
      changePassword: {
        confirm: "Change password",
        label: "Change Password",
        title: "Change Password",
      },
      create: {
        label: "New",
      },
      deactivate: {
        confirm:
          'Deactivate account "{username}"? It will no longer be able to sign in. The username is kept and it can be restored anytime.',
        label: "Deactivate",
      },
      delete: {
        confirm: 'Delete account "{username}"?',
      },
      disable: {
        confirm: 'Disable account "{username}"? It will no longer be able to sign in.',
        label: "Disable",
      },
      enable: {
        confirm: 'Enable account "{username}"?',
        label: "Enable",
      },
      grant: {
        label: "Grant",
      },
      resetMfa: {
        confirm: 'Reset two-factor authentication for "{username}"? They can re-enroll at next sign-in.',
        label: "Reset 2FA",
      },
      resetPassword: {
        label: "Reset Password",
      },
    },
    feedback: {
      batchDeleted: {
        title: "Deleted accounts: {count}",
      },
      deactivated: {
        title: "Account deactivated",
      },
      deleted: {
        title: "Account deleted",
      },
      disabled: {
        title: "Account disabled",
      },
      enabled: {
        title: "Account enabled",
      },
      mfaReset: {
        title: "Two-factor authentication reset",
      },
      passwordChanged: {
        title: "Password changed",
      },
      updated: {
        title: "Account updated",
      },
    },
    props: {
      confirmPassword: {
        label: "Confirm new password",
        placeholder: "Re-enter new password",
      },
      displayName: {
        label: "Display name",
        placeholder: "Enter a display name",
      },
      kind: {
        label: "Type",
      },
      lastLoginAt: {
        label: "Last sign-in",
      },
      lastLoginIp: {
        label: "Last sign-in IP",
      },
      newPassword: {
        label: "New password",
        placeholder: "Enter new password",
      },
      oldPassword: {
        label: "Current password",
        placeholder: "Enter current password",
      },
      password: {
        label: "Initial password",
        placeholder: "Enter initial password",
      },
      username: {
        placeholder: "Enter a username",
      },
    },
  },
};
