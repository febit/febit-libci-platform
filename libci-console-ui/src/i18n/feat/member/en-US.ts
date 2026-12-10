/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/member keys must stay identical to zh-CN.ts (guarded by test).
export default {
  member: {
    action: {
      add: {
        label: "Invite",
        title: "Invite Member",
      },
      batchRemove: {
        confirm: "Batch-remove the selected members?",
        disabled: {
          tooltip: "Please select members to remove first",
        },
        label: "Batch Remove",
      },
      remove: {
        confirm: "Remove member “{account}”?",
      },
    },
    empty: {
      noMatch: "No matching members found",
    },
    feedback: {
      added: {
        title: "Member added",
      },
      batchRemoved: {
        title: "Selected members removed",
      },
      removed: {
        title: "Member removed",
      },
      roleUpdated: {
        title: "Member role updated",
      },
    },
    filters: {
      roles: {
        placeholder: "Select role",
      },
    },
    title: "Member Management · {name}",
  },
};
