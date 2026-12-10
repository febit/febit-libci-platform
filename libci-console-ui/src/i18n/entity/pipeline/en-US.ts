/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/pipeline keys must stay identical to zh-CN.ts (guarded by test).
export default {
  pipeline: {
    action: {
      cancel: {
        confirm: "Cancel this pipeline?",
        notCancelable: {
          label: "This status cannot be canceled",
        },
        tooltip: "Cancel pipeline",
      },
      cancelOrphan: {
        label: "Force cancel",
        confirm: {
          message:
            "The runtime state of this pipeline is gone, so it cannot be canceled normally. Force cancel immediately ends the pipeline and its unfinished stages and jobs.",
          title: "Runtime state is missing",
        },
      },
      rerun: {
        confirm: "Rerun this pipeline?",
        notRerunnable: {
          label: "Only successful, failed, or canceled pipelines can be rerun",
        },
        tooltip: "Rerun",
      },
      trigger: {
        label: "Trigger Pipeline",
      },
      view: {
        label: "View pipeline #{iid}",
        tooltip: "View details",
      },
    },
    hint: {
      trigger: "Trigger pipeline for {ref} · {sha}",
      triggerLatest: "Trigger pipeline for the latest commit on {ref}",
    },
    props: {
      commitSha: {
        label: "Pinned to",
      },
      completedAt: {
        label: "Completed at",
      },
      entry: {
        label: "Entry",
        placeholder: "Overrides the default entry",
        placeholderDefault: "Leave blank to use the default entry, {entry}",
      },
      varNamespace: {
        label: "Namespace",
        defaultOption: "Default",
      },
      failureReason: {
        label: "Failure reason",
      },
      gitRepoId: {
        label: "Git Repo ID",
      },
      id: {
        label: "Global ID",
      },
      iid: {
        label: "IID",
      },
      manualWaiting: {
        desc: "{n} jobs awaiting manual confirmation",
      },
      projectId: {
        label: "Project ID",
      },
      ref: {
        label: "Branch / tag",
        placeholder: "e.g. main or refs/tags/v1.0",
      },
      gitRepo: {
        placeholder: "Select a repository",
      },
      source: {
        label: "Source",
      },
      startedAt: {
        label: "Started at",
      },
      summaryPrefix: {
        label: "Pipeline: ",
      },
      triggerGitRepo: {
        label: "Target repository",
      },
      triggeredBy: {
        prefix: "Triggered by",
      },
      updatedAt: {
        label: "Updated at",
      },
      variables: {
        label: "Variables",
        name: {
          placeholder: "e.g. NPM_TOKEN",
        },
        value: {
          placeholder: "e.g. secret-value",
        },
      },
    },
  },
};
