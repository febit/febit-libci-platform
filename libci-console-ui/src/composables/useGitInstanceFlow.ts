/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitInstanceKind } from "@/api/schema";
import type { ComputedRef, MaybeRefOrGetter } from "vue";
import { computed, toValue } from "vue";

export type GitInstanceEditTab = "basic" | "admin" | "oauth" | "quickLink";

export interface GitInstanceFlow {
  readonly tabs: readonly GitInstanceEditTab[];
  nextTabAfter: (tab: GitInstanceEditTab) => GitInstanceEditTab | null;
  includes: (tab: GitInstanceEditTab) => boolean;
}

const GITEA_TABS: readonly GitInstanceEditTab[] = ["basic", "admin", "oauth", "quickLink"];
const GITLAB_TABS: readonly GitInstanceEditTab[] = ["basic", "oauth", "quickLink"];
const BASIC_TABS: readonly GitInstanceEditTab[] = ["basic"];

const GITEA_FLOW: GitInstanceFlow = Object.freeze({
  tabs: GITEA_TABS,
  nextTabAfter: (tab: GitInstanceEditTab): GitInstanceEditTab | null => {
    switch (tab) {
      case "basic":
        return "admin";
      case "admin":
        return "oauth";
      case "oauth":
        return "quickLink";
      default:
        return null;
    }
  },
  includes: (tab: GitInstanceEditTab): boolean => GITEA_TABS.includes(tab),
});

const GITLAB_FLOW: GitInstanceFlow = Object.freeze({
  tabs: GITLAB_TABS,
  nextTabAfter: (tab: GitInstanceEditTab): GitInstanceEditTab | null => {
    switch (tab) {
      case "basic":
        return "oauth";
      case "oauth":
        return "quickLink";
      default:
        return null;
    }
  },
  includes: (tab: GitInstanceEditTab): boolean => GITLAB_TABS.includes(tab),
});

const BASIC_FLOW: GitInstanceFlow = Object.freeze({
  tabs: BASIC_TABS,
  nextTabAfter: (): GitInstanceEditTab | null => null,
  includes: (tab: GitInstanceEditTab): boolean => BASIC_TABS.includes(tab),
});

export function resolveGitInstanceFlow(kind: GitInstanceKind | "" | null | undefined): GitInstanceFlow {
  if (kind === "GITEA_CE" || kind === "GITEA_CLOUD" || kind === "GITEA_ENTERPRISE") {
    return GITEA_FLOW;
  }
  if (kind === "GITLAB_CE" || kind === "GITLAB_PREMIUM" || kind === "GITLAB_ULTIMATE") {
    return GITLAB_FLOW;
  }
  return BASIC_FLOW;
}

export function useGitInstanceFlow(
  kind: MaybeRefOrGetter<GitInstanceKind | "" | null | undefined>,
): ComputedRef<GitInstanceFlow> {
  return computed(() => resolveGitInstanceFlow(toValue(kind)));
}
