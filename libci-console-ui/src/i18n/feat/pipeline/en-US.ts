/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/pipeline keys must stay identical to zh-CN.ts (guarded by test).
export default {
  pipelineAdminList: {
    action: {
      advance: {
        confirm: "Advance this pipeline? It will move to the next step from the current state.",
        label: "Advance",
        notNeeded: {
          label: "Cannot be advanced in this state",
        },
      },
    },
    desc: "Search pipelines across all projects.",
    feedback: {
      advanced: {
        message: "Pipeline advanced.",
      },
      canceled: {
        message: "Pipeline canceled.",
      },
      forceCanceled: {
        message: "The orphaned pipeline was force-canceled.",
      },
      rerun: {
        message: "Rerun submitted; a new pipeline execution is being created.",
      },
    },
    filters: {
      status: {
        placeholder: "Select pipeline status",
      },
    },
    title: "Pipelines",
  },
};
