/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/permission keys must stay identical to zh-CN.ts (guarded by test).
export default {
  permission: {
    action: {
      batchRemove: {
        label: "Batch Remove ({count})",
      },
      remove: {
        confirm: 'Revoke permission "{code}" from account {username}?',
      },
    },
    feedback: {
      batchRemoved: {
        title: "Removed grants: {count}",
      },
      batchPartiallyRemoved: {
        title: "Removed {removed} grants, {failed} failed. Refresh and retry.",
      },
      removed: {
        title: "Grant removed",
      },
    },
  },
};
