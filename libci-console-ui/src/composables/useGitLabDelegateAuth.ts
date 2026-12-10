/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ComputedRef, MaybeRefOrGetter, Ref } from "vue";
import { computed, getCurrentScope, onScopeDispose, ref, toValue } from "vue";
import type { GitLabOAuthTokenVO } from "@/api/schema";
import type { GitLabDelegateTokenDropReason } from "@/shared/oauth/gitlab";
import {
  appendStateParam,
  clearDelegateToken,
  clearOAuthState,
  generatePkce,
  hasDelegateScope,
  isDelegateTokenUsable,
  loadDelegateToken,
  REQUIRED_DELEGATE_SCOPE,
  saveDelegateTokenFromOAuth,
  saveOAuthState,
} from "@/shared/oauth/gitlab";
import type { AppError } from "@/shared/contract";
import { useI18n } from "vue-i18n";
import { useRoute } from "vue-router";
import { GitLabOAuthApi } from "@/api";
import { useMutation } from "@/shared/composables/useMutation";
import { useGitLabAuthRelay } from "@/shared/oauth/useGitLabAuthRelay";
import { logger } from "@/shared/utils/logger";

export type GitLabAuthInterruption = "timeout" | "session-missing";

export type { GitLabDelegateTokenDropReason };

export type GitLabRelayUnavailableReason = "channel-unsupported" | "popup-blocked";

export interface GitLabDelegateAuthOptions {
  projectId: MaybeRefOrGetter<number | null>;
  gitInstanceId: MaybeRefOrGetter<string | null>;
  onGranted: (token: string) => void | Promise<void>;
  onTokenDiscarded?: (reason: GitLabDelegateTokenDropReason) => void;
  onRelayUnavailable?: (reason: GitLabRelayUnavailableReason) => void;
  onInterrupted?: (reason: GitLabAuthInterruption) => void | Promise<void>;
}

export interface GitLabDelegateAuth {
  token: Readonly<Ref<string | null>>;
  loading: Readonly<ComputedRef<boolean>>;
  error: Readonly<ComputedRef<AppError | undefined>>;
  restore: () => string | null;
  authorize: (options?: { inline?: boolean }) => Promise<void>;
  abandon: () => void;
  forget: () => void;
  reset: () => void;
}

export function useGitLabDelegateAuth(options: GitLabDelegateAuthOptions): GitLabDelegateAuth {
  const route = useRoute();
  const { t } = useI18n();

  const token = ref<string | null>(null);

  function instanceId(): string {
    return toValue(options.gitInstanceId) ?? "";
  }

  let alive = true;

  const exchangeMutation = useMutation<{ code: string; codeVerifier: string }, GitLabOAuthTokenVO>(
    body => GitLabOAuthApi.exchange({ gitInstanceId: instanceId(), body }),
    { errorsToCaller: true },
  );

  const relay = useGitLabAuthRelay({
    onSessionMissing: () => void options.onInterrupted?.("session-missing"),
    onTimeout: async () => options.onInterrupted?.("timeout"),
    onCode: async (code, state, oauth) => {
      await exchangeMutation.run({ code, codeVerifier: oauth.codeVerifier });
      // The handoff is single-use regardless of the exchange verdict or this tab's lifetime.
      clearOAuthState(state);
      if (!alive) {
        return;
      }
      const granted = exchangeMutation.data.value;
      if (exchangeMutation.error.value || !granted) {
        return;
      }
      const dropped = saveDelegateTokenFromOAuth(oauth.gitInstanceId, granted);
      if (dropped) {
        // Never use an unusable grant: report it as discarded, as restore() does.
        options.onTokenDiscarded?.(dropped);
        return;
      }
      token.value = granted.accessToken;
      await options.onGranted(granted.accessToken);
    },
  });

  if (getCurrentScope()) {
    onScopeDispose(() => {
      alive = false;
      relay.abandon();
    });
  }

  function restore(): string | null {
    const id = instanceId();
    if (!id) {
      return null;
    }
    const stored = loadDelegateToken(id);
    if (isDelegateTokenUsable(stored, REQUIRED_DELEGATE_SCOPE)) {
      token.value = stored?.accessToken ?? null;
      return token.value;
    }
    if (stored) {
      // Discard an expired or scope-insufficient token, otherwise reuse immediately hits 403 / 401.
      clearDelegateToken(id);
      options.onTokenDiscarded?.(hasDelegateScope(stored, REQUIRED_DELEGATE_SCOPE) ? "expired" : "scope-missing");
    }
    return null;
  }

  const authorizeMutation = useMutation<void, { url: string; state: string }>(async () => {
    const id = instanceId();
    const pkce = await generatePkce();
    const auth = await GitLabOAuthApi.authorize({ gitInstanceId: id, codeChallenge: pkce.codeChallenge });
    const authorizeUrl = auth.authorizeUrl;
    if (!authorizeUrl) {
      throw new Error(t("cmp.gitlabAuth.authorizeFailed"));
    }
    saveOAuthState(pkce.state, {
      gitInstanceId: id,
      projectId: toValue(options.projectId),
      codeVerifier: pkce.codeVerifier,
      returnPath: route.fullPath,
    });
    const url = appendStateParam(authorizeUrl, pkce.state);
    return {
      url,
      state: pkce.state,
    };
  });

  async function authorize(opts?: { inline?: boolean }): Promise<void> {
    let tab: Window | null = null;
    if (!opts?.inline) {
      if (!relay.channelSupported()) {
        options.onRelayUnavailable?.("channel-unsupported");
        return;
      }
      // Must open synchronously inside the click gesture or the popup is blocked; opener is dropped to prevent tabnabbing.
      tab = window.open("about:blank", "_blank");
      if (!tab) {
        options.onRelayUnavailable?.("popup-blocked");
        return;
      }
      tab.opener = null;
    }
    // Only one flow may be in flight: clear the previous pending state first.
    relay.dropPending();
    const authorize = await authorizeMutation.run();
    if (!alive) {
      tab?.close();
      return;
    }
    if (!authorize.ok) {
      tab?.close();
      return;
    }
    relay.reserve(authorize.data.state);
    logger.debug("gitlab-oauth", "Redirecting to authorize URL", { url: authorize.data.url });
    if (tab) {
      tab.location.href = authorize.data.url;
      relay.waitOn(tab);
      return;
    }
    window.location.href = authorize.data.url;
  }

  function abandon(): void {
    relay.abandon();
  }

  function forget(): void {
    const id = instanceId();
    if (id) {
      clearDelegateToken(id);
    }
    token.value = null;
  }

  function reset(): void {
    authorizeMutation.reset();
    exchangeMutation.reset();
  }

  const loading = computed(() => authorizeMutation.loading.value || exchangeMutation.loading.value);

  return {
    token,
    loading,
    error: exchangeMutation.error,
    restore,
    authorize,
    abandon,
    forget,
    reset,
  };
}
