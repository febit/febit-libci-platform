/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { MaybeRefOrGetter } from "vue";
import { computed, toValue } from "vue";
import type { AppError } from "@/shared/contract";
import type { QuickLinkKind } from "@/domain/git-repo";
import { missingContextError } from "@/shared/http/error";
import { useGiteaDelegateAuth } from "./useGiteaDelegateAuth";
import { useGitLabDelegateAuth } from "./useGitLabDelegateAuth";

export type GitDelegateAuthInterruption = "timeout" | "session-missing";

export interface GitDelegateReauthOptions {
  projectId: MaybeRefOrGetter<number | null>;
  gitInstanceId: MaybeRefOrGetter<string | null>;
  kind: MaybeRefOrGetter<QuickLinkKind | null>;
  onGranted?: (token: string) => void | Promise<void>;
  onInterrupted?: (reason: GitDelegateAuthInterruption) => void | Promise<void>;
}

export function useGitDelegateReauth(options: GitDelegateReauthOptions) {
  const common = {
    projectId: options.projectId,
    gitInstanceId: options.gitInstanceId,
    onGranted: (token: string) => options.onGranted?.(token),
    onInterrupted: (reason: GitDelegateAuthInterruption) => options.onInterrupted?.(reason),
    onRelayUnavailable: () => void auth.value.authorize({ inline: true }),
  };

  const gitea = useGiteaDelegateAuth(common);
  const gitLab = useGitLabDelegateAuth(common);

  const auth = computed(() => (toValue(options.kind) === "gitlab" ? gitLab : gitea));

  async function reauthorize(): Promise<void> {
    if (!toValue(options.kind)) {
      throw missingContextError("git delegate reauthorization: missing provider");
    }
    await auth.value.authorize();
  }

  return {
    reauthorize,
    loading: computed(() => auth.value.loading.value),
    error: computed<AppError | undefined>(() => auth.value.error.value),
  };
}
