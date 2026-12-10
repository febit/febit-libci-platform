/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { FieldRule, FormSchema } from "./core";
import {
  MAX_ACCOUNT_NAME_LENGTH,
  MAX_CI_VARIABLE_KEY_LENGTH,
  MAX_CMDB_UID_LENGTH,
  MAX_CREDENTIAL_SECRET_LENGTH,
  MAX_DESC_LENGTH,
  MAX_GIT_ADMIN_USERNAME_LENGTH,
  MAX_GIT_INSTANCE_URL_LENGTH,
  MAX_GIT_URL_LENGTH,
  MAX_NAME_LENGTH,
  MAX_NAMESPACE_LENGTH,
  MAX_OAUTH_CLIENT_ID_LENGTH,
  MAX_PASSWORD_LENGTH,
  MAX_RUNNER_DESC_LENGTH,
  MAX_RUNNER_TAG_COUNT,
  MAX_SLUG_LENGTH,
  MAX_WEBHOOK_NAME_LENGTH,
  maxCount,
  maxLength,
  name,
  repoPath,
  requiredText,
  requiredValue,
  slug,
} from "./core";

export * from "./core";

/** Gitea bot naming limits live with their domain type in the backend, not in common FieldLimits. */
export const MAX_GITEA_BOT_USERNAME_PREFIX_LENGTH = 64;
export const MAX_GITEA_BOT_EMAIL_SUFFIX_LENGTH = 120;

export const pathRules: FieldRule[] = [maxLength(MAX_SLUG_LENGTH, "base.props.path"), slug()];
export const repoPathRules: FieldRule[] = [maxLength(MAX_SLUG_LENGTH, "base.props.path"), repoPath()];

export const projectBasicSchema: FormSchema = {
  name: [requiredText("base.props.name"), name()],
  description: [maxLength(MAX_DESC_LENGTH, "base.props.description")],
};

export const projectSchema: FormSchema = {
  ...projectBasicSchema,
  path: pathRules,
};

export const runnerBasicSchema: FormSchema = {
  name: [requiredText("base.props.name"), maxLength(MAX_NAME_LENGTH, "base.props.name")],
  description: [maxLength(MAX_RUNNER_DESC_LENGTH, "entity.runner.props.labelDescription.label")],
  tags: [maxCount(MAX_RUNNER_TAG_COUNT, "base.props.tags")],
};

export const runnerCreateSchema: FormSchema = {
  ...runnerBasicSchema,
  maintenanceNote: [maxLength(MAX_RUNNER_DESC_LENGTH, "entity.runner.props.labelMaintenanceNote.label")],
};

// Contract: nested sourceAttrs uses flat keys (no dot-path in this schema), so backend @Valid covers it.
export const gitRepoBasicSchema: FormSchema = {
  name: [maxLength(MAX_NAME_LENGTH, "base.props.name")],
  path: [requiredText("base.props.path"), ...repoPathRules],
  urlSsh: [maxLength(MAX_GIT_URL_LENGTH, "entity.gitRepo.props.urlSsh.label")],
  urlHttp: [maxLength(MAX_GIT_URL_LENGTH, "entity.gitRepo.props.urlHttp.label")],
  urlHttps: [maxLength(MAX_GIT_URL_LENGTH, "entity.gitRepo.props.urlHttps.label")],
  cmdbUid: [maxLength(MAX_CMDB_UID_LENGTH, "entity.gitRepo.props.cmdbUid.label")],
  description: [maxLength(MAX_DESC_LENGTH, "base.props.description")],
};

export const gitRepoCreateSchema: FormSchema = {
  ...gitRepoBasicSchema,
  instanceId: [requiredValue("entity.gitRepo.props.instanceId.label")],
};

export const gitRepoEditSchema: FormSchema = {
  ...gitRepoBasicSchema,
};

export const ciVariableSchema: FormSchema = {
  key: [
    requiredText("cmp.ciVariable.props.key.label"),
    maxLength(MAX_CI_VARIABLE_KEY_LENGTH, "cmp.ciVariable.props.key.label"),
  ],
  namespace: [maxLength(MAX_NAMESPACE_LENGTH, "cmp.ciVariable.props.namespace.label")],
  description: [maxLength(MAX_DESC_LENGTH, "cmp.ciVariable.props.description.label")],
};

export const gitInstanceCreateSchema: FormSchema = {
  name: [requiredText("base.props.name"), maxLength(MAX_NAME_LENGTH, "base.props.name")],
  slug: [maxLength(MAX_SLUG_LENGTH, "base.props.slug"), slug()],
  kind: [requiredValue("entity.gitInstance.props.kind.label")],
  description: [maxLength(MAX_DESC_LENGTH, "base.props.description")],
};

export const gitInstanceBasicSchema: FormSchema = {
  name: [requiredText("base.props.name"), maxLength(MAX_NAME_LENGTH, "base.props.name")],
  description: [maxLength(MAX_DESC_LENGTH, "base.props.description")],
  webBaseUrl: [maxLength(MAX_GIT_INSTANCE_URL_LENGTH, "entity.gitInstance.props.webBaseUrl.label")],
  apiBaseUrl: [maxLength(MAX_GIT_INSTANCE_URL_LENGTH, "entity.gitInstance.props.apiBaseUrl.label")],
  repoBaseUrlHttp: [maxLength(MAX_GIT_INSTANCE_URL_LENGTH, "entity.gitInstance.props.repoBaseUrlHttp.label")],
  repoBaseUrlHttps: [maxLength(MAX_GIT_INSTANCE_URL_LENGTH, "entity.gitInstance.props.repoBaseUrlHttps.label")],
  repoBaseUrlSsh: [maxLength(MAX_GIT_INSTANCE_URL_LENGTH, "entity.gitInstance.props.repoBaseUrlSsh.label")],
  cmdbUid: [maxLength(MAX_CMDB_UID_LENGTH, "entity.gitInstance.props.cmdbUid.label")],
};

export const gitInstanceAdminSchema: FormSchema = {
  username: [
    requiredText("entity.gitInstance.props.quickLinkConfig.props.adminUsername.label"),
    maxLength(MAX_GIT_ADMIN_USERNAME_LENGTH, "entity.gitInstance.props.quickLinkConfig.props.adminUsername.label"),
  ],
  accessToken: [
    maxLength(MAX_CREDENTIAL_SECRET_LENGTH, "entity.gitInstance.props.quickLinkConfig.props.adminAccessToken.label"),
  ],
};

export const gitInstanceOauthSchema: FormSchema = {
  clientId: [maxLength(MAX_OAUTH_CLIENT_ID_LENGTH, "entity.gitInstance.props.quickLinkConfig.props.clientId.label")],
  clientSecret: [
    maxLength(MAX_CREDENTIAL_SECRET_LENGTH, "entity.gitInstance.props.quickLinkConfig.props.clientSecret.label"),
  ],
};

export const gitInstanceQuickLinkSchema: FormSchema = {
  usernamePrefix: [
    maxLength(
      MAX_GITEA_BOT_USERNAME_PREFIX_LENGTH,
      "entity.gitInstance.props.quickLinkConfig.props.botUsernamePrefix.label",
    ),
  ],
  emailSuffix: [
    maxLength(MAX_GITEA_BOT_EMAIL_SUFFIX_LENGTH, "entity.gitInstance.props.quickLinkConfig.props.botEmailSuffix.label"),
  ],
};

export const gitWebhookSchema: FormSchema = {
  name: [maxLength(MAX_WEBHOOK_NAME_LENGTH, "entity.webhook.props.name.label")],
};

// Contract: the Filter layer's q/username/displayName carry no backend @Size, so they stay unconstrained.
export const accountBasicSchema: FormSchema = {
  username: [requiredText("base.props.account"), maxLength(MAX_ACCOUNT_NAME_LENGTH, "base.props.account")],
  displayName: [requiredText("base.props.displayName"), maxLength(MAX_ACCOUNT_NAME_LENGTH, "base.props.displayName")],
};

// Contract: username and password caps are separate backend limits that happen to share 64.
export const loginSchema: FormSchema = {
  username: [requiredText("base.props.username"), maxLength(MAX_ACCOUNT_NAME_LENGTH, "base.props.username")],
  password: [
    requiredText("feat.auth.props.password.label"),
    maxLength(MAX_PASSWORD_LENGTH, "feat.auth.props.password.label"),
  ],
};

export const accountCreateSchema: FormSchema = accountBasicSchema;

export const accountEditSchema: FormSchema = {
  displayName: [requiredText("base.props.displayName"), maxLength(MAX_ACCOUNT_NAME_LENGTH, "base.props.displayName")],
};
