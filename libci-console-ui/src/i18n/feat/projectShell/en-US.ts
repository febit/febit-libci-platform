/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/projectShell keys must stay identical to zh-CN.ts (guarded by test).
export default {
  project: {
    desc: "Manage projects across all spaces.",
    empty: {
      none: "No projects",
      noMatch: "No projects match the filters.",
    },
    filters: {
      space: {
        placeholder: "Select space",
      },
      visibility: {
        placeholder: "Select visibility",
      },
    },
    member: {
      label: "Members",
    },
    status: {
      disabled: {
        tooltip: "The path must match the project full path (leading/trailing spaces ignored)",
      },
      pathMismatch: {
        desc: "Full path does not match",
      },
    },
  },
  projectEdit: {
    action: {
      savePath: {
        label: "Save Path",
      },
      saveVisibility: {
        label: "Save Visibility",
      },
    },
    feedback: {
      pathUpdated: {
        title: "Path updated",
      },
      updated: {
        title: "Project updated",
      },
      visibilityUpdated: {
        title: "Visibility updated",
      },
    },
    tab: {
      basic: "Basics",
      visibility: "Project properties",
    },
    title: "Edit Project · {name}",
  },
  projectHome: {
    archivedBanner:
      "This project is archived. You can view it, edit its basic information, or delete it, but you cannot change other settings.",
    action: {
      viewAll: {
        label: "View all",
      },
    },
    activityCount: "activities",
    activityHeatmap: "Activity",
    activityWindow: "Last 5 months",
    notFound: "Project not found, or it has moved to another path",
    notFoundTitle: "Project unavailable",
    recentActivity: "Recent activity",
    recentCommits: "Recent commits",
    recentEmpty: "No commits yet",
    runCount: "{n} runs for this commit",
    title: "Project · {name}",
  },
  projectActivities: {
    action: {
      view: {
        label: "View",
      },
    },
    desc: "Audit trail of operations within the project.",
    empty: {
      none: "No activity records",
      noMatch: "No activity records match the filters.",
    },
    setting: "Setting",
    title: "Activity Log",
  },
  projectIntegrations: {
    action: {
      add: {
        label: "Add integration",
      },
      create: {
        label: "Add integration",
      },
    },
    autoConfig: {
      action: {
        apply: {
          label: "Confirm and apply",
        },
        auth: {
          label: "Authorize and continue",
        },
        recheck: {
          label: "Re-query",
        },
      },
      auth: {
        granted: "Gitea authorization completed.",
        need: "Gitea authorization is required to configure this repository's webhook.",
        popupBlocked: "The authorization window was blocked. Allow pop-ups and retry.",
        timeout: "Authorization incomplete. Authorize again.",
        unsupported: "This browser does not support authorization relay. Use manual configuration.",
      },
      desc: "Automatically configure the webhook for this repository.",
      done: {
        desc: "Webhook is active. Push events trigger pipelines.",
        title: "Configuration applied",
      },
      label: "Auto-configure",
      step: {
        apply: "Apply",
        auth: "Authorize",
        inspect: "Review current state",
      },
      plan: {
        create: {
          desc: "No webhook on Gitea points to this URL yet.",
          title: "A webhook will be created",
        },
        update: {
          desc: "A webhook on Gitea already points to this URL.",
          title: "The existing webhook will be overwritten",
        },
      },
      query: {
        none: "No webhooks on Gitea yet.",
        title: "Webhooks on Gitea",
      },
      querying: "Reading webhooks from Gitea…",
      target: "URL: {url} · Event: push",
      title: "Auto-configure webhook",
    },
    empty: {
      desc: "After creation, complete the webhook setup before events can trigger pipelines.",
      none: "This repository has no Webhook integration yet",
    },
  },
  projectSettings: {
    action: {
      delete: {
        tooltip: "Requires delete permission.",
      },
    },
    lifecycle: {
      title: {
        archive: "Archive project",
        delete: "Delete project",
      },
      desc: {
        archive: "Archiving stops triggers and revokes credentials. Project data is kept.",
        delete: "Deleting stops all entry points and soft-deletes the project. Data is kept.",
      },
      intro: "Review each item. The selected action will run after you confirm.",
      checking: "Checking…",
      progress: "{done} of {total} completed",
      check: {
        repos: {
          title: "Git repositories",
          action: "Revoke credentials · disable subscriptions",
          empty: "No repositories",
        },
        runners: {
          title: "Runners",
          action: "Deregister",
          archiveAction: "Unaffected",
          empty: "No runners",
        },
        identity: {
          title: "Identity and integrations",
          action: "Block external identities",
          credentials: "Project and repository credentials",
          subscriptions: "Git subscriptions and bots",
        },
      },
      task: {
        title: "Disposal checklist",
        prepare: "Confirm cleanup",
        ready: "Cleanup confirmed. Ready to {action}",
        close: "Close",
        pending: "To confirm",
        running: "Confirming",
        done: "Confirmed",
        failed: "Confirmation failed",
        finalArchive: {
          pending: "To archive",
          running: "Archiving",
          done: "Archived",
          failed: "Archive failed",
        },
        finalDelete: {
          pending: "To delete",
          running: "Deleting",
          done: "Deleted",
          failed: "Delete failed",
        },
      },
      failure: {
        title: "Operation incomplete",
        message: "{step} failed.",
        refresh: "Retry",
        reconfirm: "Reconfirm",
      },
      preflight: {
        title: "Check failed",
        message: "Some prerequisite data could not be loaded. Retry before confirming.",
        retry: "Recheck",
      },
    },
    desc: "Manage project settings.",
    feedback: {
      pathMismatch: {
        title: "Full path does not match",
      },
      savedBasic: {
        title: "Project updated",
      },
      savedPath: {
        title: "Project path updated",
      },
      savedVisibility: {
        title: "Visibility updated",
      },
    },
    navAria: "Settings categories",
    page: {
      title: "Project Settings",
    },
    section: {
      archive: "Lifecycle",
      avatar: "Presentation",
      danger: {
        desc: "Dangerous actions; proceed with caution.",
        title: "Danger zone",
      },
      general: {
        desc: "Basic project info.",
        title: "General",
      },
    },
    title: "Project Settings · {name}",
  },
};
