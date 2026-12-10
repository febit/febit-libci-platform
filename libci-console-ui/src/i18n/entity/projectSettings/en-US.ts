/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/projectSettings keys must stay identical to zh-CN.ts (guarded by test).
export default {
  projectSettings: {
    status: {
      archived: {
        banner:
          "Project archived. Only basic info is editable. Deletion is allowed; unarchive to change other settings.",
        label: "Archived",
      },
      current: {
        label: "Current state: {state}",
      },
      normal: {
        label: "Normal (writable)",
      },
    },
  },
};
