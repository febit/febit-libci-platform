/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/admin keys must stay identical to zh-CN.ts (guarded by test).
export default {
  accountList: {
    title: "Users",
  },
  projectList: {
    title: "Projects",
  },
  account: {
    desc: "Manage all accounts on the platform.",
    empty: {
      noMatch: "No matching accounts found.",
      none: "No accounts yet",
    },
    filters: {
      status: {
        placeholder: "Select status",
      },
    },
    resetDesc: 'Set a new password for account "{username}".',
    resetDone: "Password reset; tell the account owner to sign in with the new password.",
    resetTitle: "Reset Password",
  },
  accountCreate: {
    feedback: {
      created: {
        title: "Account created",
      },
    },
    title: "New Account",
  },
  accountEdit: {
    title: "Edit Account · {name}",
    updatedLabel: "Updated at",
  },
  audit: {
    desc: "Audit trail of platform governance actions.",
    empty: {
      none: "No audit entries",
      noMatch: "No audit entries match the filters.",
    },
    filters: {
      actorType: {
        placeholder: "Select actor type",
      },
      date: {
        placeholder: "Select time range",
      },
      objectType: {
        placeholder: "Select object types",
      },
      severity: {
        placeholder: "Filter by severity",
      },
    },
    title: "Audit Log",
  },
  issuedCredential: {
    action: {
      byScope: {
        tooltip: "Find by scope",
      },
      expiring: {
        tooltip: "Find expiring",
      },
      findByToken: {
        tooltip: "Find by token",
      },
      revoke: {
        confirm: {
          title: "Revoke credential “{name}”? Its holder will no longer be able to use it.",
        },
        label: "Revoke",
      },
    },
    desc: "Credentials issued by the platform. Contents are not shown.",
    empty: {
      none: "No issued credentials yet",
      noMatch: "No matching issued credentials.",
    },
    feedback: {
      revoked: {
        message: "Credential revoked",
      },
    },
    filters: {
      scopeId: {
        placeholder: "Filter by scope ID",
      },
      scopeType: {
        placeholder: "Select scope type",
      },
      q: {
        placeholder: "Search name",
      },
      revoked: {
        active: "Not revoked",
        all: "All",
        revoked: "Revoked",
      },
      rotationGroup: {
        placeholder: "Filter by rotation group",
      },
      signingKeyId: {
        placeholder: "Filter by signing key ID",
      },
      subjectId: {
        placeholder: "Filter by subject ID",
      },
      subjectType: {
        placeholder: "Select subject type",
      },
    },
    lookup: {
      action: {
        search: {
          label: "Find",
        },
      },
      hint: "Look up a credential by its token.",
      notFound: "No issued credential matches this token",
      props: {
        token: {
          placeholder: "Paste the full token",
        },
      },
      title: "Find issued credential by token",
    },
    query: {
      action: {
        search: {
          label: "Find",
        },
      },
      byScope: {
        hint: "Shows the full history of a scope.",
        title: "Find issued credentials by scope",
      },
      empty: "No issued credentials for this query",
      expiring: {
        hint: "Shows credentials expiring before the cutoff.",
        props: {
          before: {
            placeholder: "Select cutoff time",
          },
        },
        title: "Find expiring credentials",
      },
    },
    props: {
      expiresAt: { label: "Expires at" },
      hitsLastHour: "{count} uses in the last hour",
      issued: { label: "Issued at" },
      lastUsed: { label: "Last used" },
      name: { label: "Name" },
      neverUsed: "Never used",
      revokedAt: { label: "Revoked at" },
      rotationGroup: { label: "Rotation group" },
      scope: { label: "Scope" },
      signingKeyId: { label: "Signing key ID" },
      status: { label: "Status" },
      subject: { label: "Subject" },
    },
    status: {
      active: "Active",
      expired: "Expired",
      revoked: "Revoked",
    },
    title: "Issued credentials",
  },
  grant: {
    existingHint: "{count} permissions granted. This only adds more.",
    hintAppend: "Add {count} permissions",
    hintAppendTo: "Add {count} permissions to {name}",
    loadingExisting: "Loading this account's existing permissions…",
    selectAccount: "Please select an account",
    selectCode: "Please select at least one permission code",
    success: "Permission granted",
    titleWith: "Grant · {name}",
  },
  holdout: {
    action: {
      delete: {
        confirm: "Delete the holdout record for pipeline “{pipelineId}”? This does not affect pipeline history.",
      },
      sync: {
        confirm: "Sync? This removes the holdout record.",
        label: "Sync to database",
      },
    },
    desc: "Backed-up pipeline state awaiting manual sync or removal.",
    empty: {
      none: "No holdout pipelines",
    },
    feedback: {
      deleted: {
        title: "Holdout record deleted",
      },
      synced: {
        title: "Pipeline synced to database",
      },
    },
    title: "Holdout Pipelines",
  },
  permission: {
    action: {
      batchRemove: {
        confirm: "Batch-revoke the selected grants?",
      },
    },
    desc: "Grant or revoke permissions by account.",
    empty: {
      noMatch: "No matching grants found; try adjusting the filter.",
      none: 'No grants yet. Click "Grant" to assign a permission to an account.',
    },
    filters: {
      account: {
        placeholder: "Filter by account",
      },
      code: {
        placeholder: "Enter a permission code",
      },
    },
    title: "Permissions",
  },
};
