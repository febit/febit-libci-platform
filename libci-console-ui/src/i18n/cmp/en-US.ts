/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// cmp namespace keys must stay identical to zh-CN.ts (guarded by test).
export default {
  avatar: {
    action: {
      apply: {
        label: "Apply",
      },
      cancel: {
        label: "Cancel",
      },
      change: {
        label: "Change avatar",
      },
      remove: {
        confirm: "Remove the avatar? The original image is deleted; re-upload to restore it.",
        label: "Remove avatar",
      },
      reupload: {
        label: "Re-upload",
      },
      upload: {
        label: "Upload image",
      },
    },
    adjust: "Adjust avatar",
    crop: {
      hint: "Drag to move or resize the selection.",
    },
    feedback: {
      applied: {
        title: "Avatar updated",
      },
      loadFailed: {
        title: "Avatar failed to load; retry or re-upload",
      },
      removed: {
        title: "Avatar removed",
      },
    },
    title: "Avatar",
  },
  ciVariable: {
    action: {
      add: {
        label: "New",
      },
      copy: {
        key: {
          tooltip: "Copy variable name to clipboard",
        },
        value: {
          tooltip: "Copy value to clipboard",
        },
      },
      delete: {
        confirm: {
          message: 'Delete variable "{key}"?',
          system: 'Delete system variable "{key}" (namespace {namespace})?',
        },
      },
      reveal: {
        confirm: {
          title: "Reveal plaintext for non-hidden variables. Continue?",
        },
        hide: {
          label: "Hide Plaintext",
        },
        show: {
          label: "Show Plaintext",
        },
      },
    },
    empty: {
      noMatch: "No variables match.",
      noGitRepo: "Select a repository first.",
      none: 'No variables yet. Click "New" to add one.',
    },
    feedback: {
      created: {
        title: "Variable created",
      },
      deleted: {
        title: "Variable deleted",
      },
      errorNoGitRepo: {
        title: "Select a repository first",
      },
      errorProjectNotReady: {
        title: "Project details are still loading",
      },
      updated: {
        title: "Variable updated",
      },
    },
    filters: {
      namespace: {
        placeholder: "Namespace",
      },
      kind: {
        placeholder: "Type",
      },
      masked: {
        placeholder: "Masked",
      },
    },
    props: {
      description: {
        label: "Description",
        placeholder: "Enter a variable description",
      },
      namespace: {
        label: "Namespace",
        placeholder: "Select a namespace",
        optionAll: "All namespaces",
      },
      hidden: {
        desc: "The value is hidden in the UI.",
        label: "Hidden",
      },
      key: {
        label: "Variable name",
        placeholder: "e.g. NPM_TOKEN",
      },
      kind: {
        label: "Type",
      },
      masked: {
        desc: "Masked in logs",
        label: "Masked",
      },
      protected: {
        desc: "Only for protected branches and tags",
        label: "Protected",
      },
      raw: {
        desc: "The value is used as entered",
        label: "No expansion",
      },
      value: {
        label: "Value",
        placeholder: {
          hidden: "Hidden: cannot view or edit, only delete & recreate",
          secret: "Enter a value. It is stored masked and can be revealed later if permitted.",
          update: "Leave blank to keep the current value",
          plaintext: "Enter the variable value",
        },
      },
    },
    status: {
      hidden: {
        label: "Hidden",
      },
    },
    title: {
      edit: "Edit Variable · {key}",
      project: {
        new: "New Project Variable",
      },
      gitRepo: {
        new: "New Repository Variable",
      },
      security: "Security & visibility",
      system: {
        new: "New System Variable",
      },
    },
  },
  commit: {
    files: "{n} files",
    full: "Full SHA",
    short: "Short SHA",
  },
  drawer: {
    action: {
      draftDiscard: {
        label: "Discard",
      },
      draftRestore: {
        label: "Restore",
      },
      draftUndo: {
        label: "Undo",
      },
    },
    draft: {
      offer: "The draft was auto-saved {time}. Restore it?",
    },
  },
  giteaAuth: {
    authorizeFailed: "Could not start Gitea authorization; try again later.",
  },
  gitlabAuth: {
    authorizeFailed: "Failed to get the GitLab authorization URL",
  },
  member: {
    action: {
      invite: {
        label: "Invite",
      },
    },
    feedback: {
      invited: {
        message: "Members added",
      },
    },
    props: {
      roles: {
        placeholder: "Select a role",
      },
    },
    title: {
      edit: "Edit Member",
      invite: "Invite Members",
    },
  },
  passwordStrength: {
    level: {
      fair: "Fair",
      strong: "Strong",
      veryWeak: "Very weak",
      weak: "Weak",
    },
  },
  pipelineStatus: {
    noPipeline: "No pipeline",
  },
  recentErrors: {
    action: {
      clear: {
        label: "Clear",
      },
    },
    empty: "No recent errors",
    hint: "Keeps the latest {n} errors in this session",
    requestId: "Request ID",
    title: "Errors & warnings",
  },
  refRuleHint: {
    desc: {
      ant: "Wildcards: * stays within a level, ** crosses levels, ? matches one character.",
      exact: "Exact match",
      prefix: "Prefix match",
      regex: "Regex matches the whole name",
    },
    examples: {
      doubleStar: "** crosses levels",
      fullMatch: "Regex must match the whole name",
      match: "match",
      miss: "no match",
      starOneSegment: "* stays within a level",
      title: "Examples",
    },
    title: "Matching",
  },
  refSelect: {
    empty: {
      noMatch: "No matching branch or tag",
    },
    placeholder: "Search or enter a branch / tag",
    source: {
      label: "Source",
      local: "Local",
      remote: "Remote",
    },
    kind: {
      label: "Type",
      branch: "Branch",
      tag: "Tag",
    },
  },
  gitRepoPopselect: {
    any: "Any",
    selectedCount: "Selected {n}",
  },
  gitRepoSelect: {
    placeholder: "Select repository",
  },
  selects: {
    action: {
      expandAll: {
        label: "Expand all",
      },
    },
    empty: "No options",
    namespacePlaceholder: "Select a namespace",
    gitInstancePlaceholder: "Select a Git instance",
    spacePlaceholder: "Select a parent space",
  },
  stageDisplay: {
    props: {
      iid: {
        label: "Stage #",
      },
      name: {
        label: "Stage",
      },
    },
  },
  stat: {
    all: "All runs",
    canceled: "Canceled",
    failed: "Failed",
    running: "Running",
    success: "Success",
  },
  state: {
    compositePick: "Please select a repository first",
    inProgress: "In progress",
    loadFailed: "Failed to load",
    loading: "Loading…",
    noNamespace: 'No namespaces yet. Click "New" to create one.',
    noMatchNamespace: "No matching namespace found.",
    noPipeline: "No pipelines yet",
    noMatchPipeline: "No pipelines match the filters.",
    pickGitRepoHint: "Click to select a repository to view its runners",
    pickGitRepoVarHint: "Click to select a repository to manage its CI variables",
    selJob: "Select a job to view details",
  },
  topbar: {
    action: {
      backToLanding: {
        label: "Back to Home",
      },
      enterAdmin: {
        label: "Enter admin area",
      },
      externalLink: {
        confirm: "Open",
      },
      logout: {
        confirm: "Sign out",
        label: "Sign out",
      },
      newProject: {
        label: "New Project",
      },
      newSpace: {
        label: "New Project Space",
      },
      theme: {
        dark: {
          label: "Switch to dark mode",
        },
        light: {
          label: "Switch to light mode",
        },
      },
    },
    adminMode: "Admin area",
    externalLinkMessage: "The source repository will open in a new tab.",
    externalLinkTitle: "Open external link",
    githubRepo: "Source repository",
    loggedIn: "Signed in",
    logoutMessage: "Sign out of the current account?",
    new: "New",
    notLoggedIn: "Not signed in",
    preferences: "Preferences",
    profile: "Profile",
    projectSwitch: {
      empty: "No projects",
      groupAll: "Other projects",
      groupStar: "Starred projects",
      groupPinned: "Pinned projects",
      loadFailed: "Failed to load",
      loading: "Loading…",
      tabAll: "All",
      tabStar: "Starred",
      title: "Switch project",
    },
    recentErrors: "Errors & warnings",
  },
  userSelect: {
    emptyNoMatch: "No matching accounts",
    minCharsHint: "Type a keyword to search.",
    placeholder: "Search and select an account",
  },
};
