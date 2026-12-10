/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/ciVarNamespace keys must stay identical to zh-CN.ts (guarded by test).
export default {
  ciVarNamespace: {
    action: {
      create: {
        label: "Create Namespace",
      },
      delete: {
        confirm: 'Delete Namespace "{name}"?',
      },
      save: {
        label: "Save Changes",
      },
    },
    props: {
      autoStopAt: {
        placeholder: "Select the stop time",
      },
      isProtected: {
        hint: "This does not restrict deployment refs in this version.",
        label: "Protected",
      },
      name: {
        label: "Namespace name",
        placeholder: "Enter a namespace name",
      },
      requireApproval: {
        hint: "Deployment approval is not triggered in this version.",
        label: "Require approval",
      },
    },
  },
};
