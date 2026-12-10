/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/runner keys must stay identical to zh-CN.ts (guarded by test).
export default {
  runner: {
    action: {
      copy: {
        label: "Copy",
      },
      create: {
        title: "Register Runner",
      },
      delete: {
        confirm: 'Delete Runner "{name}" (ID {id})? Its token will stop working and it will no longer receive jobs.',
      },
      edit: {
        title: "Edit Basic Info",
      },
      maintenance: {
        title: "Runner Maintenance",
      },
      register: {
        label: "Register",
      },
      rotate: {
        confirm: "Rotate the token? The old token stops working immediately. Update the Runner config.",
      },
    },
    empty: {
      noMatch: "No matching Runners.",
      none: 'No Runners yet. Click "Register" to start.',
    },
    feedback: {
      copied: {
        title: "Registration token copied",
      },
      created: {
        title: "Runner registered",
      },
      deletedOne: {
        title: "Runner deleted",
      },
      missingId: {
        message: "Cannot identify this runner; reopen the page",
      },
      missingProjectId: {
        message: "Missing project information; reopen the page",
      },
      missingGitRepoId: {
        message: "Missing repository information; reopen the page",
      },
      notFound: {
        message: "Runner not found",
      },
      rotated: {
        title: "Registration token rotated",
      },
      updated: {
        title: "Runner updated",
      },
    },
    props: {
      ariaDelete: {
        label: "Delete",
      },
      ariaExpand: {
        label: "Details",
      },
      ariaMaintain: {
        label: "Maintain",
      },
      ariaToken: {
        label: "Token",
      },
      createdBy: {
        label: "Created by",
      },
      description: {
        placeholder: "Enter a description",
      },
      disabled: {
        label: "Disabled",
      },
      executor: {
        label: "Executor",
      },
      filterAllEnabled: {
        label: "All statuses",
      },
      filterAllLevels: {
        label: "Any access level",
      },
      footerRegister: {
        label: "Register",
      },
      generating: {
        label: "Generating token…",
      },
      gotIt: {
        label: "Got it",
      },
      group: {
        environment: {
          label: "Environment",
        },
        ops: {
          label: "Ops",
        },
        ownership: {
          label: "Ownership",
        },
      },
      id: {
        label: "ID",
      },
      labelAccessLevel: {
        label: "Access level",
      },
      labelDescription: {
        label: "Description",
      },
      labelEnabled: {
        label: "Enabled",
      },
      labelLocked: {
        label: "Locked",
      },
      labelMaintenanceNote: {
        label: "Maintenance note",
      },
      labelRunUntagged: {
        label: "Run untagged jobs",
      },
      labelTimeout: {
        label: "Max timeout (sec)",
      },
      labels: {
        label: "Labels",
      },
      locked: {
        label: "Locked",
      },
      lockedHintProject: {
        hint: "Locked to this project; not shared with other projects/groups",
      },
      lockedHintGitRepo: {
        hint: "Locked to the current repository; only this repo uses it",
      },
      lockedHintSystem: {
        hint: "Locked to the registration scope; not shared with other projects/groups",
      },
      maintenance: {
        label: "Maintenance info",
      },
      maintenanceNote: {
        placeholder: "Enter maintenance note",
      },
      name: {
        label: "Name",
        placeholder: "Enter a runner name",
      },
      platform: {
        label: "Platform/Arch",
      },
      runUntaggedHint: {
        hint: "When enabled, this Runner can pick up untagged jobs. When disabled, it runs only jobs whose tags match.",
      },
      runUntaggedProtected: {
        hint: "A protected Runner runs untagged jobs only on protected branches or tags",
      },
      scope: {
        label: "Scope",
      },
      shell: {
        label: "Shell",
      },
      status: {
        label: "Status",
      },
      timeout: {
        placeholder: "Leave blank to use the system default",
      },
      token: {
        hint: "Copy the token and configure it on the Runner now. The old token is already invalid.",
        tab: {
          command: {
            doc: "Docs: register with an authentication token",
            label: "Register command",
          },
          raw: {
            label: "Token only",
          },
          toml: {
            doc: "Docs: advanced configuration",
            label: "TOML config",
          },
        },
        title: "Runner Registration Token",
      },
      validUntil: {
        label: "Valid until: ",
      },
      version: {
        label: "Version",
      },
    },
    status: {
      enabled: {
        hint: "Whether to enable immediately after registration",
        label: "Enabled",
      },
    },
  },
};
