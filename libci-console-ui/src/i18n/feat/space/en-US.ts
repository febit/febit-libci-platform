/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/space keys must stay identical to zh-CN.ts (guarded by test).
export default {
  space: {
    createChild: "+ Space",
    createProject: "+ Project",
    createSpace: "New",
    desc: "Manage all project spaces.",
    empty: {
      none: "No spaces",
      noMatch: "No spaces match the filters.",
    },
    filters: {
      visibility: {
        placeholder: "Select visibility",
      },
    },
    member: {
      label: "Members",
    },
    move: {
      label: "Move",
      title: "Move Space",
      current: "Current space",
      hintTo: 'Move "{space}" under "{target}"',
      targetParent: "Target parent space",
      feedback: {
        moved: {
          title: "Space moved",
        },
      },
    },
    delete: {
      label: "Delete",
      title: "Delete Space",
      confirm:
        "Deletes only this space, not its sub-spaces. Spaces with projects or sub-spaces cannot be deleted, and this cannot be undone.",
      feedback: {
        deleted: {
          title: "Space deleted",
        },
      },
    },
    title: "Project Spaces",
  },
  spaceEdit: {
    feedback: {
      updated: {
        title: "Space updated",
      },
    },
    title: "Edit Space Settings",
  },
  spaceMembers: {
    empty: {
      none: "No members in this space yet",
    },
  },
};
