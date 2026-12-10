/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { MemberCtx } from "@/domain/permission";
import { AuthApi } from "@/api";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { AdminScope } from "@/domain/admin-scopes";
import { brand } from "@/shared/contract";
import { toAppError } from "@/shared/http/error";
import i18n from "@/shared/i18n";
import { logger } from "@/shared/utils/logger";
import { useAuthStore } from "@/stores/auth";
import { connectRealtime, loadSessionContext } from "@/stores/bootstrapSession";
import { usePermissionStore } from "@/stores/permission";
import { useUserStore } from "@/stores/user";

export interface LoginOptions {
  /** See `useMutation.errorsToCaller`: the sign-in page renders `state.error` inline instead of a toast. */
  errorsToCaller?: boolean;
}

interface SessionGrant {
  token: string;
  username: string;
  expireAtMs?: number;
}

// `strict` rolls back the session unless `/user` + `/user/permissions` accept the token; `tolerant` is dev quick sign-in and must not block on a down backend (e2e contract).
type SessionPolicy = "strict" | "tolerant";

function emptyMemberCtx(): MemberCtx {
  return brand<{ projectId: string }, "MemberCtx">({ projectId: "" });
}

function toExpireAtMs(raw?: string): number | undefined {
  if (raw == null) {
    return undefined;
  }
  const at = Date.parse(raw);
  return Number.isFinite(at) ? at : undefined;
}

export function useLogin(options: LoginOptions = {}) {
  const auth = useAuthStore();
  const user = useUserStore();
  const permission = usePermissionStore();

  type LoginVars =
    | { type: "login"; username: string; password: string; remember: boolean }
    | { type: "mfa"; mfaToken: string; code: string; username: string; remember: boolean }
    | { type: "quick"; username: string; asAdmin: boolean; remember: boolean };

  /** Non-null between the two login steps: the password passed, the session is not issued yet. */
  const mfaChallenge = ref<{
    token: string;
    username: string;
    displayName: string;
    remember: boolean;
  } | null>(null);

  /** `state === "success"` drives caller navigation, so success may only be reported once a usable session exists. */
  async function startSession(
    grant: () => Promise<SessionGrant>,
    policy: SessionPolicy,
    remember: boolean,
  ): Promise<void> {
    const { token, username, expireAtMs } = await grant();
    auth.setSession(token, emptyMemberCtx(), expireAtMs, remember, username);
    let contextError: unknown = null;
    try {
      await loadSessionContext();
    } catch (e) {
      if (policy === "strict") {
        auth.logout();
        throw e;
      }
      contextError = e;
    }
    if (!auth.isLoggedIn) {
      auth.logout();
      throw toAppError("SESSION_NOT_ESTABLISHED", i18n.global.t("error.SESSION_NOT_ESTABLISHED"), "business", "error");
    }
    if (contextError != null) {
      logger.warn("auth", "Quick login: session context not loaded, continuing with the local session", contextError);
    }
    logger.debug("auth", "Session established", { username, expireAtMs });
    connectRealtime();
  }

  const { state, run, reset } = useMutation<LoginVars, void>(
    async vars => {
      if (vars.type === "login") {
        const res = await AuthApi.login({ body: { username: vars.username, password: vars.password } });
        if (res.mfaRequired) {
          const accountName = res.account?.username ?? vars.username;
          mfaChallenge.value = {
            token: res.mfaToken ?? "",
            username: accountName,
            displayName: res.account?.displayName ?? accountName,
            remember: vars.remember,
          };
          return;
        }
        await startSession(
          async () => ({
            token: res.token ?? "",
            username: res.account?.username ?? vars.username,
            expireAtMs: toExpireAtMs(res.expireAt),
          }),
          "strict",
          vars.remember,
        );
        return;
      }
      if (vars.type === "mfa") {
        await startSession(
          async () => {
            const res = await AuthApi.loginMfa({ body: { mfaToken: vars.mfaToken, code: vars.code } });
            return {
              token: res.token ?? "",
              username: res.account?.username ?? vars.username,
              expireAtMs: toExpireAtMs(res.expireAt),
            };
          },
          "strict",
          vars.remember,
        );
        // Keep the challenge on failure so a mistyped code can be retried.
        mfaChallenge.value = null;
        return;
      }
      if (vars.asAdmin) {
        permission.setCodes([...permission.codes, AdminScope.PlatformAdmin]);
      }
      await startSession(
        async () => ({ token: `Fake ${vars.username}`, username: vars.username }),
        "tolerant",
        vars.remember,
      );
    },
    { errorsToCaller: options.errorsToCaller },
  );

  function showWelcome() {
    const p = user.profile;
    const name = p?.displayName || p?.username || i18n.global.t("enum.accountKind.USER");
    useFeedback().notify({ kind: "success", message: i18n.global.t("feat.auth.welcomeBack", { name }) });
  }

  async function login(username: string, password: string, remember = true): Promise<void> {
    await run({ type: "login", username, password, remember });
    if (mfaChallenge.value) {
      // A challenge is not a session: return to idle so the caller renders the code step, not a redirect.
      reset();
      return;
    }
    if (state.value.kind === "success") {
      showWelcome();
    }
  }

  async function loginMfa(code: string): Promise<void> {
    const challenge = mfaChallenge.value;
    if (!challenge) {
      return;
    }
    await run({
      type: "mfa",
      mfaToken: challenge.token,
      code,
      username: challenge.username,
      remember: challenge.remember,
    });
    if (state.value.kind === "success") {
      showWelcome();
    }
  }

  function cancelMfa(): void {
    mfaChallenge.value = null;
    reset();
  }

  async function quickLogin(username: string, asAdmin = true, remember = true): Promise<void> {
    await run({ type: "quick", username, asAdmin, remember });
    if (state.value.kind === "success") {
      showWelcome();
    }
  }

  async function logout() {
    try {
      await AuthApi.logout();
    } finally {
      auth.logout();
    }
  }

  return {
    state,
    mfaChallenge,
    login,
    loginMfa,
    cancelMfa,
    quickLogin,
    logout,
  };
}
