/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/project keys must stay identical to zh-CN.ts (guarded by test).
export default {
  project: {
    action: {
      archive: {
        confirm: {
          message:
            'Archive "{fullPath}"? The project becomes restricted: basic info stays editable, other configuration changes require unarchive. Project and repository credentials will be revoked and must be reissued after unarchive.',
          title: "Archive Project",
        },
        label: "Archive",
      },
      copyPath: {
        label: "Copy full path",
      },
      create: {
        label: "New",
      },
      delete: {
        confirm: {
          label: "Confirm Delete",
          message: 'Delete project "{fullPath}"?',
          path: {
            hint: "Enter the project full path to confirm.",
          },
          title: "Delete Project",
          tooltip: "The path must match the project full path (leading/trailing spaces ignored)",
        },
        label: "Delete Project",
      },
      editAvatar: {
        label: "Edit avatar",
      },
      goMembers: {
        label: "Go to member management",
      },
      setPath: {
        confirm: {
          label: "Confirm Change",
          message: 'Change the path of "{fullPath}"? Existing links will stop working.',
          path: {
            hint: "Confirms the target project, to prevent mistakes.",
          },
          title: "Change Project Path",
          tooltip: "Enter the current path to confirm",
        },
        label: "Change path",
      },
      setVisibility: {
        confirm: 'Change visibility to "{value}"?',
      },
      unarchive: {
        confirm: {
          message: 'Unarchive "{fullPath}"? The project becomes writable and credentials must be reissued.',
          title: "Unarchive Project",
        },
        label: "Unarchive",
      },
    },
    feedback: {
      archived: {
        title: "Project archived",
      },
      deleted: {
        title: "Project deleted",
      },
      unarchived: {
        title: "Project unarchived",
      },
    },
    props: {
      avatar: {
        desc: "It may take a while for the new image to appear everywhere.",
      },
      description: {
        hint: "Describe the project's purpose.",
        placeholder: "Enter a project description",
      },
      name: {
        hint: "Shown in menus and project lists.",
        placeholder: "Enter a project name",
      },
      path: {
        hint: "The project URL path; changing it invalidates the old address.",
        label: "Path",
        placeholder: "e.g. my-project",
      },
      visibility: {
        desc: "Control who can see this project.",
      },
    },
  },
};
