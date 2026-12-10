/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GiteaOAuthState } from "./gitea";
import {
  claimGiteaHandoffMail,
  clearGiteaHandoffMail,
  clearOAuthState,
  GITEA_OAUTH_CHANNEL,
  isGiteaOAuthHandoff,
  isOwnGiteaHandoff,
  loadOAuthState,
} from "./gitea";
import { getCurrentScope, onScopeDispose, ref } from "vue";
import { logger } from "@/shared/utils/logger";

const HANDOFF_TIMEOUT_MS = 3 * 60 * 1000;
const TAB_POLL_MS = 1000;

export interface GiteaAuthRelayHandlers {
  onCode: (code: string, state: string, oauth: GiteaOAuthState) => Promise<void>;
  onSessionMissing: () => void;
  onTimeout: () => Promise<void>;
}

/** Security: the new tab hands back only a one-time `code`, claimed here with this tab's own `state`. */
export function useGiteaAuthRelay(handlers: GiteaAuthRelayHandlers) {
  const pendingState = ref<string | null>(null);
  let channel: BroadcastChannel | null = null;
  let handoffTimer: number | undefined;
  let tabPollTimer: number | undefined;

  /** Fire-and-forget callbacks: a rejection here must not become an unhandled rejection. */
  function fire(pending: Promise<unknown>): void {
    void pending.catch(e => logger.error("gitea-oauth", "Failed to handle the cross-tab auth handoff", e));
  }

  function stop(): void {
    if (handoffTimer !== undefined) {
      window.clearTimeout(handoffTimer);
      handoffTimer = undefined;
    }
    if (tabPollTimer !== undefined) {
      window.clearInterval(tabPollTimer);
      tabPollTimer = undefined;
    }
    channel?.close();
    channel = null;
  }

  function abandon(): void {
    stop();
    pendingState.value = null;
  }

  /** Must clear the session too, or a stale code could still be claimed. */
  function dropPending(): void {
    if (pendingState.value) {
      clearOAuthState(pendingState.value);
      clearGiteaHandoffMail(pendingState.value);
      abandon();
    }
  }

  function channelSupported(): boolean {
    return typeof BroadcastChannel !== "undefined";
  }

  function reserve(state: string): void {
    pendingState.value = state;
  }

  function waitOn(tab: Window | null): void {
    stop();
    channel = new BroadcastChannel(GITEA_OAUTH_CHANNEL);
    channel.onmessage = (ev: MessageEvent) => {
      fire(onMessage(ev.data as unknown));
    };
    handoffTimer = window.setTimeout(() => {
      fire(onTimeout());
    }, HANDOFF_TIMEOUT_MS);
    if (tab) {
      tabPollTimer = window.setInterval(() => {
        if (tab.closed) {
          fire(onTimeout());
        }
      }, TAB_POLL_MS);
    }
    // The callback may have broadcast before this channel existed; check the durable mail too.
    fire(claimMailedHandoff());
  }

  /** BroadcastChannel delivery can be lost when the callback tab closes immediately. The mail survives it. */
  async function claimMailedHandoff(): Promise<boolean> {
    const state = pendingState.value;
    if (!state) {
      return false;
    }
    const code = claimGiteaHandoffMail(state);
    if (!code) {
      return false;
    }
    await onMessage({ type: "gitea-oauth-code", state, code });
    return true;
  }

  async function onTimeout(): Promise<void> {
    // Check before clearing pending state: a mailed code may have arrived just before the tab closed.
    if (await claimMailedHandoff()) {
      return;
    }
    dropPending();
    stop();
    await handlers.onTimeout();
  }

  async function onMessage(data: unknown): Promise<void> {
    if (!isGiteaOAuthHandoff(data)) {
      return;
    }
    if (!isOwnGiteaHandoff(data, pendingState.value)) {
      return;
    }
    // Single-use: clear the mail so a late timeout tick cannot replay the same code.
    clearGiteaHandoffMail(data.state);
    abandon();
    const oauth = loadOAuthState(data.state);
    if (!oauth) {
      handlers.onSessionMissing();
      return;
    }
    await handlers.onCode(data.code, data.state, oauth);
  }

  // Guarded for non-component callers; release channel and timers on unmount, or the 1s poll leaks.
  if (getCurrentScope()) {
    onScopeDispose(() => {
      dropPending();
      stop();
    });
  }

  return {
    channelSupported,
    reserve,
    waitOn,
    dropPending,
    abandon,
  };
}
