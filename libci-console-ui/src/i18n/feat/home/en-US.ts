/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/home keys must stay identical to zh-CN.ts (guarded by test).
export default {
  home: {
    createWizard: {
      action: {
        addMeOwner: {
          label: "Add me as Owner",
        },
        addOwners: {
          label: "Add Owners",
        },
        selectTarget: {
          label: "Select a target space first",
        },
      },
      feedback: {
        createdProject: {
          title: "Project created",
        },
        createdSpace: {
          title: "Project space created",
        },
        invalidNamePath: {
          desc: "The name cannot produce a valid path; please fill the path manually",
        },
        noCreateChild: {
          desc: "No permission to create a sub-space here; select another space",
        },
        noCreateProject: {
          desc: "No permission to create a project",
        },
      },
      filters: {
        owners: {
          placeholder: "Select additional Owner accounts",
        },
        targetSpace: {
          label: "Target space",
          placeholder: {
            admin: "Leave empty to create a top-level space in the root",
            projectUser: "Select the space to create the project in",
            user: "Select the target space to create a sub-space under",
          },
        },
      },
      owner: {
        divider: {
          project: "Project Owners",
          space: "Space Owners",
        },
      },
      props: {
        name: {
          placeholder: "Enter a name",
        },
        path: {
          autoGen: {
            label: "Auto-generated: {slug}",
          },
          label: "Path",
          placeholder: "Enter a path",
        },
        description: {
          placeholder: "Enter a description",
        },
      },
      title: {
        project: "New Project",
        space: "New Project Space",
      },
    },
    landing: {
      emptyActivity: "Shows recent activity from pinned projects, or from other projects when none are pinned.",
      tabActivity: "Recent Activity",
      unknownActor: "Unknown actor",
      unknownProject: "Unknown project",
    },
    overview: {
      empty: {
        noMatch: "No matching pipelines found",
      },
      recentPipelines: "Recent Pipelines",
    },
    preferences: {
      desc: "Personalize your workbench.",
      option: {
        decorativeAnimations: "Decorative animations",
        decorativeAnimationsHint: "Decorative motion across the interface.",
        highlightAuto: "Auto (follow system)",
        highlightHint: "Syntax coloring for YAML / JSON and other code blocks. Auto follows the theme.",
        highlightTheme: "Code highlight theme",
        showPageHeaderDesc: "Page description",
        showPageHeaderDescHint: "Show the description text below the page title.",
        theme: "Theme",
        themeDark: "Dark",
        themeHint: "Controls the light / dark appearance of the whole interface.",
        themeLight: "Light",
        themeSystem: "System",
      },
      section: {
        appearance: {
          title: "Appearance",
        },
        code: {
          title: "Code",
        },
      },
    },
    profile: {
      admin: "Administrator",
      desc: "View and manage your account information.",
      editProfile: "Edit Profile",
      empty: {
        noProfile: "No account profile yet",
      },
      feedback: {
        noProfileError: {
          desc: "Current account profile is missing",
        },
        pwdMismatch: {
          desc: "The two new passwords do not match",
        },
      },
      group: {
        account: "Account",
        security: "Security",
        time: "Time",
      },
      member: "Member",
      mfa: {
        desc: "Signing in requires an extra verification code once enabled.",
        disable: {
          confirm: "Turn off",
          desc: "Signing in will require only the password. Enter the current code to confirm.",
          title: "Turn off two-step verification",
        },
        disabled: "Off",
        disableLabel: "Turn off two-step verification",
        enable: "Turn on two-step verification",
        enabled: "On",
        enrolledAt: "Enrolled",
        enroll: {
          confirm: "Turn on",
          desc: "Scan the QR code and enter the 6-digit code.",
          props: {
            secret: {
              label: "Key",
            },
          },
          secretHint: "Can be entered manually; the code refreshes every 30 seconds.",
          title: "Turn on two-step verification",
        },
        feedback: {
          disabled: {
            title: "Two-step verification turned off",
          },
          enabled: {
            title: "Two-step verification turned on",
          },
        },
        statusLabel: "Two-step verification",
      },
      status: {
        pwdDisabled: {
          tooltip: "Please fill in current, new, and confirmation passwords",
        },
      },
      title: "Profile",
    },
    projects: {
      action: {
        star: {
          label: "Star",
        },
        pin: {
          label: "Pin",
        },
        unstar: {
          label: "Unstar",
        },
        unpin: {
          label: "Unpin",
        },
        loadMore: {
          label: "Load more",
        },
      },
      allSpaces: "All spaces",
      count: "Showing {shown} of {total} projects",
      createProject: "New",
      empty: {
        noMatch: "No projects match your filters",
      },
      emptyHint: "No projects yet — create one to get started",
      enter: "Open project",
      feedback: {
        starred: {
          title: "Starred",
        },
        unstarred: {
          title: "Removed from stars",
        },
        pin: {
          title: "Pinned",
        },
        unpin: {
          title: "Unpinned",
        },
        pinFailed: {
          title: "Failed to update pin",
        },
        pinLimit: {
          desc: "You can pin up to {max} projects",
        },
        reorderFailed: {
          title: "Failed to save pin order",
        },
      },
      pinned: {
        add: "Add to pinned",
        searchPlaceholder: "Search projects",
      },
      dragHandle: {
        label: "Drag to reorder",
      },
      spaceTree: "Project Spaces",
    },
  },
};
