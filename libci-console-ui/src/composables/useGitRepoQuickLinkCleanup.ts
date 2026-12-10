/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitRepoCardData } from "@/api/schema";
import type { QuickLinkKind } from "@/domain/git-repo";
import { quickLinkKindOfRepo, splitRepoPath } from "@/domain/git-repo";
import { useI18n } from "vue-i18n";

import { GITEA_DELEGATE_TOKEN_HEADER, GiteaBotsApi, GITLAB_DELEGATE_TOKEN_HEADER, GitLabBotsApi } from "@/api";
import { projectNotLoadedError } from "@/shared/http/error";
import { useMutation } from "@/shared/composables/useMutation";
import {
  REQUIRED_DELEGATE_SCOPE as GITEA_REQUIRED_DELEGATE_SCOPE,
  isDelegateTokenUsable as isGiteaTokenUsable,
  loadDelegateToken as loadGiteaDelegateToken,
} from "@/shared/oauth/gitea";
import {
  REQUIRED_DELEGATE_SCOPE as GITLAB_REQUIRED_DELEGATE_SCOPE,
  isDelegateTokenUsable as isGitLabTokenUsable,
  loadDelegateToken as loadGitLabDelegateToken,
} from "@/shared/oauth/gitlab";
import { useProjectStore } from "@/stores/project";

interface CleanupArgs {
  row: GitRepoCardData;
  kind: QuickLinkKind;
  token: string;
}

export const GIT_REPO_QUICKLINK_REAUTH_REQUIRED = "GIT_REPO_QUICKLINK_REAUTH_REQUIRED";

function usableDelegateToken(row: GitRepoCardData, kind: QuickLinkKind): string | null {
  const instanceId = row.instanceId == null ? null : String(row.instanceId);
  if (!instanceId) {
    return null;
  }
  if (kind === "gitea") {
    const token = loadGiteaDelegateToken(instanceId);
    return token && isGiteaTokenUsable(token, GITEA_REQUIRED_DELEGATE_SCOPE) ? token.accessToken : null;
  }
  const token = loadGitLabDelegateToken(instanceId);
  return token && isGitLabTokenUsable(token, GITLAB_REQUIRED_DELEGATE_SCOPE) ? token.accessToken : null;
}

export function hasUsableDelegateToken(row: GitRepoCardData): boolean {
  const kind = quickLinkKindOfRepo(row);
  if (!kind) {
    return true;
  }
  return usableDelegateToken(row, kind) !== null;
}

export function useGitRepoQuickLinkCleanup() {
  const projectStore = useProjectStore();
  const { t } = useI18n();

  const cleanupMutation = useMutation<CleanupArgs, void>(
    ({ row, kind, token }) => {
      const projectId = projectStore.projectId;
      if (projectId == null) {
        throw projectNotLoadedError();
      }
      if (kind === "gitea") {
        const { owner, name } = splitRepoPath(row.path);
        return GiteaBotsApi.remove({
          projectId,
          gitInstanceId: row.instanceId ?? 0,
          owner,
          repo: name,
          headers: { [GITEA_DELEGATE_TOKEN_HEADER]: token },
        });
      }
      return GitLabBotsApi.revoke({
        projectId,
        gitInstanceId: row.instanceId ?? 0,
        projectPath: row.path,
        headers: { [GITLAB_DELEGATE_TOKEN_HEADER]: token },
      });
    },
    { errorsToCaller: true },
  );

  function needsCleanup(row: GitRepoCardData): boolean {
    return quickLinkKindOfRepo(row) !== null;
  }

  async function cleanupForUnbind(row: GitRepoCardData): Promise<void> {
    const kind = quickLinkKindOfRepo(row);
    if (!kind) {
      return;
    }
    const token = usableDelegateToken(row, kind);
    if (!token) {
      throw Object.assign(new Error(t("feat.projectGitRepos.lifecycle.reauth.issue")), {
        code: GIT_REPO_QUICKLINK_REAUTH_REQUIRED,
        domain: "business",
        severity: "warning",
        channel: "inline",
      });
    }
    const result = await cleanupMutation.run({ row, kind, token });
    if (!result.ok) {
      throw result.error;
    }
  }

  return { needsCleanup, cleanupForUnbind, cleanupMutation };
}
