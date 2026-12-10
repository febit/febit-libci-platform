/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/projectOps keys must stay identical to zh-CN.ts (guarded by test).
export default {
  projectJobs: {
    action: {
      viewLog: {
        label: "View log",
      },
      viewVisual: {
        label: "Visual form",
      },
    },
    section: {
      context: {
        label: "Context",
      },
      execution: {
        label: "Execution",
      },
      historyAttempts: {
        label: "Attempt history",
      },
      log: {
        label: "Log",
      },
      overview: {
        label: "Overview",
      },
      thisExecution: {
        label: "Execution details",
      },
      timeline: {
        label: "Timeline",
      },
    },
    tab: {
      detail: "Details",
      info: "Overview",
      spec: "Definition",
      vars: "Variables",
    },
  },
  projectMembers: {
    desc: "Manage project members and their roles.",
    empty: {
      none: "No members yet",
      noMatch: "No members match the role filter.",
    },
  },
  projectPipeline: {
    title: "Pipeline #{iid}",
  },
  projectPipelines: {
    action: {
      expand: {
        label: "Details",
      },
    },
    feedback: {
      action: {
        view: {
          label: "View run",
        },
      },
      rerun: {
        desc: "A new run has been created; view it now.",
        title: "Pipeline rerun completed",
      },
      triggered: {
        desc: "Pipeline #{iid} created; view its run status.",
        title: "Pipeline Triggered",
      },
    },
  },
  projectRunners: {
    desc: "Manage Runners at all levels.",
  },
  projectVariables: {
    desc: "Manage CI variables at all levels.",
  },
  projectWebhook: {
    section: {
      credentials: "Credentials",
      events: "Recent events",
    },
    test: {
      preview: {
        exclude: {
          desc: "This branch/tag matches an exclude rule and will not trigger the pipeline.",
        },
        include: {
          desc: "This ref matches an include rule and is eligible to trigger the pipeline.",
        },
        invalid: {
          desc: "Invalid regex; saving will be rejected",
        },
        loading: "Evaluating…",
        none: {
          desc: "No rule matched (allows all when no include rule is set)",
        },
        placeholder: "e.g. refs/heads/main",
      },
    },
    title: "Webhook Integration",
  },
  projectCiSettings: {
    feedback: {
      removed: {
        title: "Setting removed",
      },
    },
    section: {
      autoStrategy: "Automation strategy",
      pathDepth: "Path & Depth",
      protectedRefs: "Ref policies",
      timeoutKeep: "Timeout & retention",
    },
  },
  ciVarNamespaces: {
    action: {
      create: {
        label: "New",
        title: "New namespace",
      },
      edit: {
        title: "Edit Namespace",
      },
    },
    desc: "Manage project namespaces.",
    feedback: {
      created: {
        title: "Namespace created",
      },
      deleted: {
        title: 'Namespace "{name}" deleted',
      },
      updated: {
        title: "Namespace updated",
      },
    },
  },
  job: {
    label: {
      withId: "Job #{id}",
    },
  },
  jobSpecView: {
    hint: {
      blockPipeline: "Blocks pipeline",
      membersOnly: "Team members only",
      noArtifacts: "No artifacts",
    },
  },
};
