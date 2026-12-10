/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/gitRepo keys must stay identical to zh-CN.ts (guarded by test).
export default {
  gitRepo: {
    action: {
      copyPath: {
        label: "Copy Path",
      },
      unbind: {
        label: "Unlink",
        confirm: {
          message: 'Unlink "{name}" from the project?',
        },
      },
      link: {
        label: "Link Manually",
      },
    },
    props: {
      cmdbUid: {
        label: "CMDB asset ID",
      },
      description: {
        placeholder: "Enter a repository description",
      },
      instanceId: {
        label: "Git instance",
      },
      name: {
        placeholder: "Enter a repository display name",
      },
      path: {
        placeholder: "e.g. group/repo, nested segments allowed",
      },
      sourceAttrs: {
        homeUrl: {
          label: "Homepage URL",
        },
        namespaceId: {
          label: "Namespace ID",
        },
        namespacePath: {
          label: "Namespace path",
        },
        orgId: {
          label: "Organization ID",
        },
        orgPath: {
          label: "Organization path",
        },
        gitRepoId: {
          label: "Source repo ID",
        },
        rootNamespaceId: {
          label: "Root namespace ID",
        },
        rootNamespacePath: {
          label: "Root namespace path",
        },
      },
      urlHttp: {
        label: "HTTP clone URL",
      },
      urlHttps: {
        label: "HTTPS clone URL",
      },
      cloneUrl: {
        placeholder: "Paste a clone URL",
        add: "Add clone URL",
        overwrite: "A clone URL of this type already exists. Overwrite it?",
        removeConfirm: "Delete clone URL “{url}”?",
        prefixError: "URL must start with ssh://, http:// or https://, or be {'user@host:path'}",
        formatError: "Invalid clone URL format",
      },
      urlSsh: {
        label: "SSH clone URL",
      },
      sshKeyCredential: {
        privateKey: {
          label: "Private key",
          placeholder: "Paste the private key",
        },
        passphrase: {
          label: "Passphrase",
          placeholder: "Leave empty if none",
        },
      },
      passwordCredential: {
        username: {
          label: "Username",
        },
        password: {
          label: "Password / Access Token",
          placeholder: "Password or personal access token (PAT)",
        },
      },
    },
  },
};
