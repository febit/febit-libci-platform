/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/webhook keys must stay identical to zh-CN.ts (guarded by test).
export default {
  webhook: {
    action: {
      addRef: {
        label: "Add Rule",
      },
      copyAll: {
        label: "Copy URL and token",
      },
      disable: {
        confirm: "Disable this integration? Deliveries will be ignored and no pipeline will run.",
        label: "Disable",
      },
      edit: {
        tooltip: "Edit config",
      },
      enable: {
        label: "Enable",
      },
      remove: {
        confirm: "Deleting this integration stops its events from triggering pipelines. Continue?",
        label: "Delete",
      },
      rotate: {
        confirm:
          "Rotating the token revokes the current token immediately. Update the Webhook configuration on your Git platform. Continue?",
        label: "Rotate token",
      },
      save: {
        label: "Save config",
      },
      test: {
        label: "Test",
      },
    },
    feedback: {
      disabled: {
        title: "Integration disabled",
      },
      enabled: {
        title: "Integration enabled",
      },
      removed: {
        title: "Integration deleted",
      },
      saved: {
        title: "Webhook config saved",
      },
      tokenRotated: {
        title: "Token rotated; update the Webhook configuration on your Git platform",
      },
    },
    props: {
      enabled: {
        label: "Enable",
      },
      eventOptions: {
        mergeRequest: {
          label: "Merge request",
        },
        push: {
          label: "Branch push",
        },
        tag: {
          label: "Tag push",
        },
        tagRemoved: {
          label: "Tag deletion",
        },
      },
      events: {
        label: "Subscribed events",
      },
      name: {
        default: "Default",
        label: "Config name",
        placeholder: "Leave blank for default",
      },
      refs: {
        any: {
          label: "Any",
        },
        label: "Branches & tags",
        placeholder: "refs/heads/main",
      },
      refsExclude: {
        label: "Exclude",
      },
      refsInclude: {
        label: "Include",
      },
      token: {
        hint: "The token is shown only once. Copy it and update your Git platform configuration.",
        label: "Token",
      },
      url: {
        label: "URL",
      },
    },
    status: {
      stopped: {
        desc: "Webhook disabled. Events no longer trigger pipelines.",
      },
    },
  },
};
