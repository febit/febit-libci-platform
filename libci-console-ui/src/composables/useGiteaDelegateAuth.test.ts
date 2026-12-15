/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GiteaOAuthState } from "@/shared/oauth/gitea";
import { effectScope } from "vue";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useGiteaDelegateAuth } from "@/composables/useGiteaDelegateAuth";

const api = vi.hoisted(() => ({
  exchange: vi.fn(async (): Promise<{ accessToken: string }> => ({ accessToken: "tok" })),
  authorize: vi.fn(async (): Promise<{ authorizeUrl: string }> => ({
    authorizeUrl: "https://gitea.example/oauth/authorize",
  })),
}));

const gitea = vi.hoisted(() => ({
  loadDelegateToken: vi.fn((): unknown => null),
  isDelegateTokenUsable: vi.fn(() => false),
  hasDelegateScope: vi.fn(() => false),
  clearDelegateToken: vi.fn(),
  clearOAuthState: vi.fn(),
  saveDelegateTokenFromOAuth: vi.fn(),
  saveOAuthState: vi.fn(),
  generatePkce: vi.fn(async () => ({ state: "s", codeVerifier: "v", codeChallenge: "c" })),
  appendPkceParams: vi.fn((url: string) => url),
  REQUIRED_DELEGATE_SCOPE: "write:repository",
}));

interface RelayHandlers {
  onCode: (code: string, state: string, oauth: GiteaOAuthState) => Promise<void>;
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

vi.mock("@/api", () => ({ GiteaOAuthApi: api }));
vi.mock("@/shared/oauth/gitea", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/oauth/gitea")>()),
  ...gitea,
}));
vi.mock("@/shared/oauth/useGiteaAuthRelay", () => ({
  useGiteaAuthRelay: (handlers: RelayHandlers) => {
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

describe("composables/useGiteaDelegateAuth (delegated auth flow)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    relay.handlers = null;
    api.exchange.mockResolvedValue({ accessToken: "tok" });
    api.authorize.mockResolvedValue({ authorizeUrl: "https://gitea.example/oauth/authorize" });
  });

  it("restore reuses stored token and sets token", () => {
    gitea.loadDelegateToken.mockReturnValue({ accessToken: "saved" });
    gitea.isDelegateTokenUsable.mockReturnValue(true);

    const cb = makeCallbacks();
    const auth = useGiteaDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    expect(auth.restore()).toBe("saved");
    expect(auth.token.value).toBe("saved");
    expect(cb.onTokenDiscarded).not.toHaveBeenCalled();
  });

  it("restore drops insufficient scope token and reports scope-missing", () => {
    gitea.loadDelegateToken.mockReturnValue({ accessToken: "t", scope: "read:repository" });
    gitea.isDelegateTokenUsable.mockReturnValue(false);
    gitea.hasDelegateScope.mockReturnValue(false);

    const cb = makeCallbacks();
    const auth = useGiteaDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    expect(auth.restore()).toBeNull();
    expect(gitea.clearDelegateToken).toHaveBeenCalledWith("g1");
    expect(cb.onTokenDiscarded).toHaveBeenCalledWith("scope-missing");
    expect(auth.token.value).toBeNull();
  });

  it("restore drops expired token and reports expired", () => {
    gitea.loadDelegateToken.mockReturnValue({
      accessToken: "t",
      scope: "write:repository",
      obtainedAt: 0,
      expiresIn: 1,
    });
    gitea.isDelegateTokenUsable.mockReturnValue(false);
    gitea.hasDelegateScope.mockReturnValue(true);

    const cb = makeCallbacks();
    const auth = useGiteaDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    expect(auth.restore()).toBeNull();
    expect(cb.onTokenDiscarded).toHaveBeenCalledWith("expired");
  });

  it("restore returns null without gitInstanceId or storage", () => {
    const cb = makeCallbacks();
    const auth = useGiteaDelegateAuth({ projectId: null, gitInstanceId: null, ...cb });

    expect(auth.restore()).toBeNull();
    expect(gitea.loadDelegateToken).not.toHaveBeenCalled();
    expect(cb.onTokenDiscarded).not.toHaveBeenCalled();
  });

  it("forget clears stored token and resets token", () => {
    const cb = makeCallbacks();
    const auth = useGiteaDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    auth.forget();

    expect(gitea.clearDelegateToken).toHaveBeenCalledWith("g1");
    expect(auth.token.value).toBeNull();
  });

  it("abandon delegates to relay.abandon to stop waiting", () => {
    const cb = makeCallbacks();
    const auth = useGiteaDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    auth.abandon();

    expect(relay.abandon).toHaveBeenCalled();
  });

  it("reset clears exchange error", async () => {
    api.exchange.mockRejectedValue(new Error("boom"));
    const cb = makeCallbacks();
    const auth = useGiteaDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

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
    const auth = useGiteaDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    await auth.authorize();

    expect(cb.onRelayUnavailable).toHaveBeenCalledWith("channel-unsupported");
    expect(open).not.toHaveBeenCalled();
    open.mockRestore();
  });

  it("authorize popup: blocked window goes to popup-blocked", async () => {
    relay.channelSupported.mockReturnValue(true);
    const open = vi.spyOn(window, "open").mockReturnValue(null);
    const cb = makeCallbacks();
    const auth = useGiteaDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    await auth.authorize();

    expect(cb.onRelayUnavailable).toHaveBeenCalledWith("popup-blocked");
    open.mockRestore();
  });

  it("authorize popup: URL received switches page and calls waitOn(tab)", async () => {
    relay.channelSupported.mockReturnValue(true);
    const tab: FakeTab = { closed: false, opener: null, location: { href: "" }, close: vi.fn() };
    const open = vi.spyOn(window, "open").mockReturnValue(tab as unknown as Window);
    const cb = makeCallbacks();
    const auth = useGiteaDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    await auth.authorize();

    expect(open).toHaveBeenCalledWith("about:blank", "_blank");
    expect(tab.opener).toBeNull();
    expect(tab.location.href).toContain("https://gitea.example/oauth/authorize");
    expect(relay.dropPending).toHaveBeenCalled();
    // The in-flight state must be registered, otherwise the new tab's code broadcast is rejected by isOwnGiteaHandoff.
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
    const auth = useGiteaDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    await auth.authorize();

    expect(tab.location.href).toBe("");
    expect(relay.reserve).not.toHaveBeenCalled();
    expect(relay.waitOn).not.toHaveBeenCalled();
    open.mockRestore();
  });

  it("authorize inline: full-page redirect without popup, caller handles continuation", async () => {
    const readHref = stubLocation();
    const open = vi.spyOn(window, "open").mockReturnValue(null);
    const cb = makeCallbacks();
    const auth = useGiteaDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    await auth.authorize({ inline: true });

    expect(open).not.toHaveBeenCalled();
    expect(relay.waitOn).not.toHaveBeenCalled();
    expect(relay.reserve).toHaveBeenCalledWith("s");
    expect(cb.onRelayUnavailable).not.toHaveBeenCalled();
    expect(readHref()).toContain("https://gitea.example/oauth/authorize");
  });

  it("relay onCode: successful exchange stores token, sets token, calls onGranted", async () => {
    api.exchange.mockResolvedValue({ accessToken: "newTok" });
    const cb = makeCallbacks();
    const auth = useGiteaDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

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
    expect(gitea.clearOAuthState).toHaveBeenCalledWith("state1");
    expect(gitea.saveDelegateTokenFromOAuth).toHaveBeenCalledWith(
      "g1",
      expect.objectContaining({ accessToken: "newTok" }),
    );
    expect(auth.token.value).toBe("newTok");
    expect(cb.onGranted).toHaveBeenCalledWith("newTok");
  });

  it("relay onCode: failed exchange stores nothing and does not continue", async () => {
    api.exchange.mockRejectedValue(new Error("boom"));
    const cb = makeCallbacks();
    const auth = useGiteaDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb });

    await relay.handlers!.onCode("code1", "state1", {
      gitInstanceId: "g1",
      projectId: null,
      codeVerifier: "v",
      returnPath: "/",
    });

    expect(gitea.clearOAuthState).toHaveBeenCalledWith("state1");
    expect(gitea.saveDelegateTokenFromOAuth).not.toHaveBeenCalled();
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
    const auth = scope.run(() => useGiteaDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb }))!;

    const pending = auth.authorize();
    await vi.waitFor(() => expect(api.authorize).toHaveBeenCalled());
    scope.stop();
    resolveAuthorize({ authorizeUrl: "https://gitea.example/oauth/authorize" });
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
    const auth = scope.run(() => useGiteaDelegateAuth({ projectId: null, gitInstanceId: "g1", ...cb }))!;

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

    expect(gitea.saveDelegateTokenFromOAuth).not.toHaveBeenCalled();
    expect(auth.token.value).toBeNull();
    expect(cb.onGranted).not.toHaveBeenCalled();
  });
});
