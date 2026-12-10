/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/ciSettings keys must stay identical to zh-CN.ts (guarded by test).
export default {
  ciSettings: {
    action: {
      addRef: {
        label: "Add rule",
      },
      delete: {
        confirm: "Delete this setting?",
      },
      deleteRef: {
        confirm: "Delete this protection rule?",
      },
    },
    props: {
      autoCancel: {
        hint: "Automatic cancellation of older runs is not available in this version.",
        label: "Auto-cancel redundant pipelines",
      },
      autoDevops: {
        hint: "Automatic CI/CD pipeline generation is not available in this version.",
        label: "Enable Auto DevOps",
      },
      buildTimeout: {
        label: "Build timeout (seconds)",
        placeholder: "Default {DEFAULT}",
      },
      configPath: {
        label: "CI config file path",
        placeholder: "Default {DEFAULT}",
      },
      defaultBranch: {
        label: "Default branch",
        placeholder: "Default {DEFAULT}",
      },
      gitDepth: {
        label: "Git fetch depth",
        placeholder: "Default {DEFAULT}",
      },
      keepLatestArtifact: {
        hint: "Automatic cleanup of older artifacts is not available in this version.",
        label: "Keep latest build artifact",
      },
      pattern: {
        placeholder: "e.g. refs/heads/main",
      },
      sharedEnabled: {
        hint: "Allow using project group shared Runners",
        label: "Enable shared Runner",
      },
    },
  },
};
