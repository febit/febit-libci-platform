/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitLabOAuthState } from "@/shared/oauth/gitlab";
import { effectScope } from "vue";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useGitLabDelegateAuth } from "@/composables/useGitLabDelegateAuth";

const api = vi.hoisted(() => ({
  exchange: vi.fn(async (): Promise<{ accessToken: string }> => ({ accessToken: "tok" })),
  authorize: vi.fn(async (): Promise<{ authorizeUrl: string }> => ({
    authorizeUrl: "https://gitlab.example/oauth/authorize",
  })),
}));

const gitlab = vi.hoisted(() => ({
  loadDelegateToken: vi.fn((): unknown => null),
  isDelegateTokenUsable: vi.fn(() => false),
  hasDelegateScope: vi.fn(() => false),
  clearDelegateToken: vi.fn(),
  clearOAuthState: vi.fn(),
  saveDelegateTokenFromOAuth: vi.fn(),
  saveOAuthState: vi.fn(),
  generatePkce: vi.fn(async () => ({ state: "s", codeVerifier: "v", codeChallenge: "c" })),
  // GitLab only appends state here; the challenge already went to the backend as a query param.
  appendStateParam: vi.fn((url: string, state: string) => `${url}${url.includes("?") ? "&" : "?"}state=${state}`),
  // Kept as a spy to prove the Gitea-style helper is never used on the GitLab path.
  appendPkceParams: vi.fn((url: string) => url),
  REQUIRED_DELEGATE_SCOPE: "api",
}));

interface RelayHandlers {
  onCode: (code: string, state: string, oauth: GitLabOAuthState) => Promise<void>;
  onSessionMissing: () => void;
  onTimeout: () => Promise<void>;
}

interface FakeTab {
  closed: boolean;
  opener: unknown;
  location: { href: string };
  close: () => void;
}

const relay = vi.hoisted(() => ({
  channelSupported: vi.fn(() => true),
  reserve: vi.fn(),
  dropPending: vi.fn(),
  waitOn: vi.fn(),
  abandon: vi.fn(),
  handlers: null as RelayHandlers | null,
}));

const i18n = vi.hoisted(() => ({ t: vi.fn((key: string) => key) }));
const feedback = vi.hoisted(() => ({ message: vi.fn(), notify: vi.fn() }));

vi.mock("@/api", () => ({ GitLabOAuthApi: api }));
vi.mock("@/shared/oauth/gitlab", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/oauth/gitlab")>()),
  ...gitlab,
}));
vi.mock("@/shared/oauth/useGitLabAuthRelay", () => ({
  useGitLabAuthRelay: (handlers: RelayHandlers) => {
    relay.handlers = handlers;
    return {
      channelSupported: relay.channelSupported,
      reserve: relay.reserve,
      dropPending: relay.dropPending,
      waitOn: relay.waitOn,
      abandon: relay.abandon,
    };
  },
}));
vi.mock("vue-i18n", async importOriginal => ({
  ...(await importOriginal<typeof import("vue-i18n")>()),
  useI18n: () => ({ t: i18n.t }),
}));
vi.mock("vue-router", () => ({ useRoute: () => ({ fullPath: "/return" }) }));
vi.mock("@/shared/composables/useFeedback", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/composables/useFeedback")>()),
  useFeedback: () => ({ message: feedback.message, notify: feedback.notify }),
}));

function makeCallbacks() {
  return {
    onGranted: vi.fn<(token: string) => void>(),
    onTokenDiscarded: vi.fn<(reason: string) => void>(),
    onRelayUnavailable: vi.fn<(reason: string) => void>(),
    onInterrupted: vi.fn<(reason: string) => void>(),
  };
}

function stubLocation() {
  let navHref = "";
  Object.defineProperty(window, "location", {
    configurable: true,
    get: () => ({
      get href() {
        return navHref;
      },
      set href(v: string) {
        navHref = v;
      },
    }),
  });
  return () => navHref;
}

describe("composables/useGitLabDelegateAuth (delegated auth flow)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    relay.handlers = null;
    relay.channelSupported.mockReturnValue(true);
    gitlab.loadDelegateToken.mockReturnValue(null);
    gitlab.isDelegateTokenUsable.mockReturnValue(false);
    gitlab.hasDelegateScope.mockReturnValue(false);
    gitlab.saveDelegateTokenFromOAuth.mockReturnValue(null);
    api.exchange.mockResolvedValue({ accessToken: "tok" });
    api.authorize.mockResolvedValue({ authorizeUrl: "https://gitlab.example/oauth/authorize" });
  });

  it("restore reuses stored token and sets token", () => {
    gitlab.loadDelegateToken.mockReturnValue({ accessToken: "saved" });
    gitlab.isDelegateTokenUsable.mockReturnValue(true);

    const cb = makeCallbacks();
    const auth = useGitLabDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    expect(auth.restore()).toBe("saved");
    expect(auth.token.value).toBe("saved");
    expect(cb.onTokenDiscarded).not.toHaveBeenCalled();
  });

  it("restore drops insufficient scope token and reports scope-missing", () => {
    gitlab.loadDelegateToken.mockReturnValue({ accessToken: "t", scope: "read_api" });
    gitlab.isDelegateTokenUsable.mockReturnValue(false);
    gitlab.hasDelegateScope.mockReturnValue(false);

    const cb = makeCallbacks();
    const auth = useGitLabDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    expect(auth.restore()).toBeNull();
    expect(gitlab.clearDelegateToken).toHaveBeenCalledWith("g1");
    expect(cb.onTokenDiscarded).toHaveBeenCalledWith("scope-missing");
    expect(auth.token.value).toBeNull();
  });

  it("restore drops expired token and reports expired", () => {
    gitlab.loadDelegateToken.mockReturnValue({
      accessToken: "t",
      scope: "api",
      obtainedAt: 0,
      expiresIn: 1,
    });
    gitlab.isDelegateTokenUsable.mockReturnValue(false);
    gitlab.hasDelegateScope.mockReturnValue(true);

    const cb = makeCallbacks();
    const auth = useGitLabDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    expect(auth.restore()).toBeNull();
    expect(cb.onTokenDiscarded).toHaveBeenCalledWith("expired");
  });

  it("restore returns null without gitInstanceId or storage", () => {
    const cb = makeCallbacks();
    const auth = useGitLabDelegateAuth({ projectId: null, gitInstanceId: null, ...cb });

    expect(auth.restore()).toBeNull();
    expect(gitlab.loadDelegateToken).not.toHaveBeenCalled();
    expect(cb.onTokenDiscarded).not.toHaveBeenCalled();
  });

  it("forget clears stored token and resets token", () => {
    const cb = makeCallbacks();
    const auth = useGitLabDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    auth.forget();

    expect(gitlab.clearDelegateToken).toHaveBeenCalledWith("g1");
    expect(auth.token.value).toBeNull();
  });

  it("abandon delegates to relay.abandon to stop waiting", () => {
    const cb = makeCallbacks();
    const auth = useGitLabDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    auth.abandon();

    expect(relay.abandon).toHaveBeenCalled();
  });

  it("reset clears exchange error", async () => {
    api.exchange.mockRejectedValue(new Error("boom"));
    const cb = makeCallbacks();
    const auth = useGitLabDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    await relay.handlers!.onCode("c", "s", {
      gitInstanceId: "g1",
      projectId: null,
      codeVerifier: "v",
      returnPath: "/",
    });
    expect(auth.error.value).toBeDefined();

    auth.reset();
    expect(auth.error.value).toBeUndefined();
  });

  it("authorize popup: unsupported channel calls onRelayUnavailable without opening window", async () => {
    relay.channelSupported.mockReturnValue(false);
    const open = vi.spyOn(window, "open").mockReturnValue(null);
    const cb = makeCallbacks();
    const auth = useGitLabDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    await auth.authorize();

    expect(cb.onRelayUnavailable).toHaveBeenCalledWith("channel-unsupported");
    expect(open).not.toHaveBeenCalled();
    open.mockRestore();
  });

  it("authorize popup: blocked window goes to popup-blocked", async () => {
    relay.channelSupported.mockReturnValue(true);
    const open = vi.spyOn(window, "open").mockReturnValue(null);
    const cb = makeCallbacks();
    const auth = useGitLabDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    await auth.authorize();

    expect(cb.onRelayUnavailable).toHaveBeenCalledWith("popup-blocked");
    open.mockRestore();
  });

  it("authorize popup: challenge in query, state only added by appendStateParam", async () => {
    relay.channelSupported.mockReturnValue(true);
    const tab: FakeTab = { closed: false, opener: null, location: { href: "" }, close: vi.fn() };
    const open = vi.spyOn(window, "open").mockReturnValue(tab as unknown as Window);
    const cb = makeCallbacks();
    const auth = useGitLabDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    await auth.authorize();

    // GitLab passes the challenge to the backend via query, not by rewriting the URL in the frontend.
    expect(api.authorize).toHaveBeenCalledWith({ gitInstanceId: "g1", codeChallenge: "c" });
    expect(gitlab.generatePkce).toHaveBeenCalled();
    expect(gitlab.appendStateParam).toHaveBeenCalledWith("https://gitlab.example/oauth/authorize", "s");
    expect(gitlab.appendPkceParams).not.toHaveBeenCalled();
    expect(tab.location.href).toBe("https://gitlab.example/oauth/authorize?state=s");
    // The in-flight state must be registered, otherwise the new tab's code broadcast is rejected by isOwnGitLabHandoff.
    expect(relay.dropPending).toHaveBeenCalled();
    expect(relay.reserve).toHaveBeenCalledWith("s");
    expect(relay.waitOn).toHaveBeenCalledWith(tab);
    expect(cb.onRelayUnavailable).not.toHaveBeenCalled();
    open.mockRestore();
  });

  it("authorize popup: empty exchange URL reclaims blank page without reserve or waitOn", async () => {
    relay.channelSupported.mockReturnValue(true);
    api.authorize.mockResolvedValue({ authorizeUrl: "" }); // fn throws → run resolves undefined
    const tab: FakeTab = { closed: false, opener: null, location: { href: "" }, close: vi.fn() };
    const open = vi.spyOn(window, "open").mockReturnValue(tab as unknown as Window);
    const cb = makeCallbacks();
    const auth = useGitLabDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    await auth.authorize();

    expect(tab.close).toHaveBeenCalled();
    expect(tab.location.href).toBe("");
    expect(relay.reserve).not.toHaveBeenCalled();
    expect(relay.waitOn).not.toHaveBeenCalled();
    open.mockRestore();
  });

  it("authorize inline: full-page redirect without popup, caller handles continuation", async () => {
    const readHref = stubLocation();
    const open = vi.spyOn(window, "open").mockReturnValue(null);
    const cb = makeCallbacks();
    const auth = useGitLabDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    await auth.authorize({ inline: true });

    expect(open).not.toHaveBeenCalled();
    expect(relay.waitOn).not.toHaveBeenCalled();
    expect(relay.reserve).toHaveBeenCalledWith("s");
    expect(gitlab.appendStateParam).toHaveBeenCalledWith("https://gitlab.example/oauth/authorize", "s");
    expect(gitlab.appendPkceParams).not.toHaveBeenCalled();
    expect(cb.onRelayUnavailable).not.toHaveBeenCalled();
    expect(readHref()).toContain("https://gitlab.example/oauth/authorize?state=s");
  });

  it("relay onCode: successful exchange stores token, sets token, calls onGranted", async () => {
    api.exchange.mockResolvedValue({ accessToken: "newTok" });
    const cb = makeCallbacks();
    const auth = useGitLabDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    await relay.handlers!.onCode("code1", "state1", {
      gitInstanceId: "g1",
      projectId: null,
      codeVerifier: "v",
      returnPath: "/",
    });

    expect(api.exchange).toHaveBeenCalledWith({
      gitInstanceId: "g1",
      body: { code: "code1", codeVerifier: "v" },
    });
    expect(gitlab.clearOAuthState).toHaveBeenCalledWith("state1");
    expect(gitlab.saveDelegateTokenFromOAuth).toHaveBeenCalledWith(
      "g1",
      expect.objectContaining({ accessToken: "newTok" }),
    );
    expect(auth.token.value).toBe("newTok");
    expect(cb.onGranted).toHaveBeenCalledWith("newTok");
  });

  it("relay onCode: failed exchange stores nothing and does not continue", async () => {
    api.exchange.mockRejectedValue(new Error("boom"));
    const cb = makeCallbacks();
    const auth = useGitLabDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    await relay.handlers!.onCode("code1", "state1", {
      gitInstanceId: "g1",
      projectId: null,
      codeVerifier: "v",
      returnPath: "/",
    });

    expect(gitlab.clearOAuthState).toHaveBeenCalledWith("state1");
    expect(gitlab.saveDelegateTokenFromOAuth).not.toHaveBeenCalled();
    expect(cb.onGranted).not.toHaveBeenCalled();
    expect(auth.token.value).toBeNull();
  });

  it("authorize: URL from scope release skips reserve / waitOn and closes blank page", async () => {
    relay.channelSupported.mockReturnValue(true);
    let resolveAuthorize!: (v: { authorizeUrl: string }) => void;
    api.authorize.mockImplementation(() => new Promise<{ authorizeUrl: string }>(r => (resolveAuthorize = r)));
    const tab: FakeTab = { closed: false, opener: null, location: { href: "" }, close: vi.fn() };
    const open = vi.spyOn(window, "open").mockReturnValue(tab as unknown as Window);
    const cb = makeCallbacks();
    const scope = effectScope();
    const auth = scope.run(() => useGitLabDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb }))!;

    const pending = auth.authorize();
    await vi.waitFor(() => expect(api.authorize).toHaveBeenCalled());
    scope.stop();
    resolveAuthorize({ authorizeUrl: "https://gitlab.example/oauth/authorize" });
    await pending;

    expect(tab.close).toHaveBeenCalled();
    expect(relay.reserve).not.toHaveBeenCalled();
    expect(relay.waitOn).not.toHaveBeenCalled();
    expect(tab.location.href).toBe("");
    open.mockRestore();
  });

  it("relay onCode: successful exchange after scope release skips token and continuation", async () => {
    let resolveExchange!: (v: { accessToken: string }) => void;
    api.exchange.mockImplementation(() => new Promise<{ accessToken: string }>(r => (resolveExchange = r)));
    const cb = makeCallbacks();
    const scope = effectScope();
    const auth = scope.run(() => useGitLabDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb }))!;

    const pending = relay.handlers!.onCode("code1", "state1", {
      gitInstanceId: "g1",
      projectId: null,
      codeVerifier: "v",
      returnPath: "/",
    });
    await vi.waitFor(() => expect(api.exchange).toHaveBeenCalled());
    scope.stop();
    resolveExchange({ accessToken: "newTok" });
    await pending;

    expect(gitlab.saveDelegateTokenFromOAuth).not.toHaveBeenCalled();
    expect(auth.token.value).toBeNull();
    expect(cb.onGranted).not.toHaveBeenCalled();
  });
});
