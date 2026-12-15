/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/gitRepo keys must stay identical to zh-CN.ts (guarded by test).
export default {
  gitRepoAdminList: {
    action: {
      view: {
        label: "View details",
        tooltip: "View details",
      },
    },
    detail: {
      title: "Git repository details · {name}",
      sections: {
        lifecycle: "Lifecycle",
        overview: "Overview",
        source: "Source details",
        urls: "Access URLs",
      },
      urlHome: "Home",
      urlHttp: "HTTP",
      urlHttps: "HTTPS",
      urlSsh: "SSH",
    },
    desc: "Search repositories across all projects.",
    empty: {
      noMatch: "No matching repositories found.",
      none: "No repositories yet",
    },
    filters: {
      archived: {
        placeholder: "Select archive status",
      },
      deleted: {
        placeholder: "Select deletion status",
      },
    },
    title: "Git Repositories",
  },
  projectGitRepos: {
    action: {
      copyId: {
        label: "Copy ID",
      },
      pin: {
        label: "Pin",
      },
      unpin: {
        label: "Unpin",
      },
      loadMore: {
        label: "Load more",
      },
      unarchive: {
        label: "Unarchive",
      },
    },
    count: "Loaded {shown} of {total} repositories",
    desc: "Code repositories associated with the project.",
    pinned: {
      add: "Add to pinned",
      searchPlaceholder: "Search repositories",
    },
    dragHandle: {
      label: "Drag to reorder",
    },
    empty: {
      noMatch: "No matching repositories found.",
      none: "No repositories linked to this project yet",
      allPinned: "Repositories on this page are pinned in the “Pinned” section above.",
    },
    unbind: {
      confirm: {
        title: "Unlink repository",
        message: "Unlink “{name}”? It will no longer appear in this project.",
      },
    },
    lifecycle: {
      archive: {
        title: "Archive repository",
        desc: "Archiving stops pipeline triggers for this repository.",
        confirm: {
          title: "Archive repository",
          message:
            'Archiving "{name}" revokes repository credentials, disables subscriptions and deregisters runners. Reconfigure them after unarchiving.',
        },
        success: "Repository archived",
      },
      unbind: {
        title: "Unlink repository",
        desc: "Unlink this repository from the project.",
        confirm: {
          label: "Confirm unlink",
          tooltip: "Must match the full repository path (leading/trailing spaces ignored)",
          pathHint: "Enter the full repository path to confirm.",
          pathMismatch: "Must match the full repository path (leading/trailing spaces ignored)",
        },
        success: "Repository unlinked",
      },
      unarchive: {
        confirm: {
          title: "Unarchive repository",
          message: 'Unarchiving "{name}" requires reconfiguring credentials, subscriptions and runners. Continue?',
        },
      },
      check: {
        webhooks: {
          title: "Webhook subscriptions",
          empty: "No subscriptions",
        },
        credentials: {
          title: "Credentials",
          empty: "No active scoped credentials",
        },
        runners: {
          title: "Runners",
          empty: "No runners",
        },
      },
      task: {
        title: "Cleanup checklist",
        intro: "These items are cleaned up in two steps.",
        checking: "Checking…",
        noItems: "Nothing to clean up — you can {action} directly.",
        progress: "{done} of {total} completed",
        prepare: "Start cleanup",
        ready: "Ready to {action}",
        close: "Close",
        state: {
          webhooks: {
            pending: "To disable",
            running: "Disabling",
            done: "Disabled",
            failed: "Disable failed",
          },
          credentials: {
            pending: "To revoke",
            running: "Revoking",
            done: "Revoked",
            failed: "Revoke failed",
          },
          runners: {
            pending: "To deregister",
            running: "Deregistering",
            done: "Deregistered",
            failed: "Deregistration failed",
          },
          auth: {
            pending: "To authorize",
            running: "Authorizing",
            done: "Authorized",
            failed: "Authorization failed",
          },
          cleanup: {
            pending: "To clean up",
            running: "Cleaning up",
            done: "Cleaned up",
            failed: "Cleanup failed",
          },
          finalArchive: {
            pending: "To archive",
            running: "Archiving",
            done: "Archived",
            failed: "Archive failed",
          },
          finalUnbind: {
            pending: "To unlink",
            running: "Unlinking",
            done: "Unlinked",
            failed: "Unlink failed",
          },
        },
      },
      step: {
        authorize: "Authorize Git platform",
        cleanupQuickLink: "Clean up Git platform authorization",
        revokeCredentials: "Revoke scoped credentials",
        disableWebhooks: "Disable subscriptions",
        deregisterRunners: "Deregister runners",
        archive: "Archive repository",
        unlink: "Unlink repository",
      },
      failure: {
        title: "Operation incomplete",
        message: "{step} failed; subsequent steps were stopped.",
        refresh: "Retry",
        reconfirm: "Reconfirm",
      },
      preflight: {
        title: "Check failed",
        message: "Some prerequisite data could not be loaded. Retry before continuing.",
        retry: "Recheck",
      },
      props: {
        never: "Never expires",
        noTags: "No tags",
      },
      reauth: {
        message: "Git platform authorization is required to unlink.",
        issue: "Reauthorize",
      },
    },
    feedback: {
      unbound: {
        title: "Repository unlinked",
      },
      unarchived: {
        title: "Repository unarchived",
      },
      pin: {
        title: "Pinned",
      },
      unpin: {
        title: "Unpinned",
      },
      pinFailed: {
        title: "Failed to pin",
      },
      pinLimit: {
        desc: "You can pin at most {max} repositories",
      },
      reorderFailed: {
        title: "Failed to reorder",
      },
      credentialPartialSaved: {
        title: "Some credentials were saved; check the failed ones.",
      },
    },
    section: {
      extra: "Additional info",
      link: "Link details",
      cloneAddr: "Repository URLs",
      credential: "Credentials",
      connection: "Connection",
    },
    credential: {
      hint: "The credential type depends on the clone URL protocol.",
      sshTitle: "SSH credentials",
      passwordTitle: "Password credentials",
      sshRemoveConfirm:
        "Delete this SSH credential? Code will then be pulled with the repository's default credential.",
      pwdRemoveConfirm: "Delete this username/password credential?",
      none: "Add a clone URL to see credentials.",
      addSsh: "Add SSH credential",
      addPwd: "Add username/password credential",
      discard: "Discard changes",
      undo: "Undo",
      notConfigured: "No access credential configured",
      sshConfigured: "SSH private key configured ({type})",
      sshConfiguredNoType: "SSH private key configured",
      pwdConfigured: "Configured account: {username}",
      tokenConfigured: "Access token configured",
      reenterSecret: "Secret values are hidden after saving. Re-enter the value to change it.",
      pendingRemove: "This credential will be deleted on save.",
    },
    quickLink: {
      title: "Quick connect repositories",
      trigger: {
        label: "Quick connect",
      },
      step: {
        auth: "Authorize",
        select: "Select repository",
        review: "Confirm details",
        credential: "Confirm credential",
      },
      auth: {
        instancePlaceholder: "Select a Git instance",
        pickHint: "Only instances with quick connect enabled are listed.",
        scopeUpgraded: "Authorization scopes insufficient; please authorize again.",
        expired: "Authorization expired; please authorize again.",
        start: "Start authorization",
        instanceRequired: "Select a Git instance first",
        unsupportedKind: "This Git instance type does not support quick connect",
      },
      select: {
        searchPlaceholder: "Search repositories",
        search: "Search",
        selectHint: "Select a repository to continue",
        empty: "No repositories available to link",
        noAdmin: "Requires repository Maintainer permission",
        alreadyImported: "Already linked",
        boundChecking: "Checking linked repositories…",
        boundFailed: "Could not verify linked repositories. Some may be duplicated.",
        private: "Private",
        next: "Next",
        gitRepoRequired: "Select a repository first",
        selected: "Selected: {name}",
      },
      review: {
        desc: "Details filled in automatically. Continue to confirm.",
        credentialPending: "The access token will be generated in the next step.",
        confirm: "Confirm and authorize",
        continue: "Continue",
      },
      credential: {
        cloneUrl: "Clone URL",
        username: "Username",
        token: "Access token",
        tokenOnce: "Copy and store the token securely.",
        confirm: "Confirm and link",
      },
      confirm: {
        success: "Repository linked.",
      },
      webhook: {
        failed: "Repository linked, but the Webhook is not configured. Pushes will not trigger pipelines.",
      },
      discard: {
        title: "Discard authorization?",
        message: "An access token was created, but the repository is not linked. Closing will not revoke the token.",
        confirm: "Discard and close",
      },
      action: {
        reAuth: {
          label: "Reauthorize",
        },
        back: {
          label: "Back",
        },
      },
      handoff: {
        received: "Authorization result received, continuing…",
        noSession: "Authorization session expired. Please authorize again.",
        timeoutTitle: "No authorization result",
        timeout: "Authorization incomplete. Try again.",
        useInline: "Reauthorize on this page",
      },
      callback: {
        processing: "Completing authorization…",
        processingHint: "Please keep this page open.",
        missingParams: "Authorization expired. Please authorize again",
        failedTitle: "Authorization incomplete",
        exchangeFailed: "Failed to obtain the access token",
        backHome: "Back to home",
        closeTab: "Close this page",
        handoffTitle: "Authorization completed",
        handoffForwarded: "Return to the original window to continue linking",
        handoffUnsupported: "Authorize again in the original window",
        signInRequired: "A valid sign-in session is required. Sign in again.",
      },
    },
  },
  projectGitRepoHome: {
    title: "{name}",
    back: "Back to repositories",
    archivedBanner:
      "This repository was archived on {date}. You can view files, clone it, and unlink it, but you cannot trigger pipelines or change repository settings.",
    archivedBannerNoDate:
      "This repository is archived. You can view files, clone it, and unlink it, but you cannot trigger pipelines or change repository settings.",
    archivedReadonly: "Repository archived. Unarchive to edit.",
    header: {
      noDefaultBranch: "Not set",
    },
    actions: {
      trigger: "Trigger Pipeline",
      star: "Star",
      unstar: "Unstar",
      enter: "Open repository",
      openHome: "Open repository homepage",
    },
    overview: {
      branchTitle: "Branches",
      tagTitle: "Tags",
      commitsTitle: "Recent Commits",
      noBranches: "No branches",
      noTags: "No tags",
      noCommits: "No commits yet",
      defaultBranchOption: "Default branch",
      filterRefs: "Filter branches or tags",
      noMatchRefs: "No branches or tags match the filter",
      loadMore: "Load more",
      commitCount: "Showing {shown} of {total}",
      refresh: "Refresh",
      source: {
        local: "Platform",
        gitHost: "Remote",
        localNoBranchFilter: "Platform commits are not filtered by branch",
        configure: "Configure",
      },
    },
    settings: {
      defaultBranch: "Default branch",
      defaultBranchHint: "Uses the repository's own default branch when unset.",
      basic: "Basic Information",
      sourceAttrs: "Source Attributes",
      danger: "Danger Zone",
      archive: "Archive Repository",
      archiveHint: "Archiving cleans up credentials, subscriptions and runners.",
      unlink: "Unlink repository",
      deleteHint: "Unlinking cleans up Git integrations. The repository and pipeline history are kept.",
    },
    feedback: {
      saved: "Repository settings saved",
      defaultBranchUpdated: "Default branch updated",
    },
  },
};
