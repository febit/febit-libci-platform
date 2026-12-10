/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitInstanceKind, GitRepoCardData } from "@/api/schema";

export type QuickLinkKind = "gitea" | "gitlab";

export function quickLinkKindOf(kind: GitInstanceKind | null | undefined): QuickLinkKind | null {
  if (kind === "GITLAB_CE" || kind === "GITLAB_PREMIUM" || kind === "GITLAB_ULTIMATE") {
    return "gitlab";
  }
  if (kind === "GITEA_CE" || kind === "GITEA_CLOUD" || kind === "GITEA_ENTERPRISE") {
    return "gitea";
  }
  return null;
}

export function quickLinkKindOfRepo(repo: GitRepoCardData): QuickLinkKind | null {
  const kind = quickLinkKindOf(repo.instance?.kind);
  if (!kind || !repo.instanceId || !repo.path) {
    return null;
  }
  return kind === "gitea" && !repo.orgPath ? null : kind;
}

/**
 * `GitRepoBrief.path` is the full "owner/repo" (unique per git instance). APIs that take the owner
 * and the repository name separately must split it; passing the full path as the name makes the
 * caller prepend the owner a second time.
 */
export function splitRepoPath(path: string | null | undefined): { owner: string; name: string } {
  const full = path ?? "";
  const slash = full.lastIndexOf("/");
  if (slash <= 0 || slash === full.length - 1) {
    return { owner: "", name: full };
  }
  return { owner: full.slice(0, slash), name: full.slice(slash + 1) };
}
