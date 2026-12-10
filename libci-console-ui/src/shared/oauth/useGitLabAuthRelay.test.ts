/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { clearOAuthState, loadOAuthState } from "@/shared/oauth/gitlab";
import { useGitLabAuthRelay } from "./useGitLabAuthRelay";

// Collects every BroadcastChannel instance so a test can simulate a cross-tab message.
const channelInstances: BroadcastChannelMock[] = [];

class BroadcastChannelMock {
  onmessage: ((ev: MessageEvent) => void) | null = null;
  close = vi.fn();

  constructor() {
    channelInstances.push(this);
  }
}

vi.stubGlobal("BroadcastChannel", BroadcastChannelMock);

const mail = vi.hoisted(() => ({
  claim: vi.fn((_state: string): string | null => null),
  clear: vi.fn(),
}));

vi.mock("@/shared/oauth/gitlab", async importOriginal => {
  const real = await importOriginal<typeof import("@/shared/oauth/gitlab")>();
  return {
    ...real,
    claimGitLabHandoffMail: mail.claim,
    clearGitLabHandoffMail: mail.clear,
    // The relay only checks state ownership, so a parsable session is enough.
    loadOAuthState: vi.fn(() => ({
      gitInstanceId: "g1",
      projectId: null,
      codeVerifier: "v",
      returnPath: "/",
    })),
    clearOAuthState: vi.fn(),
  };
});

const HANDOFF = { type: "gitlab-oauth-code", state: "s1", code: "c1" } as const;
const HANDOFF_TIMEOUT_MS = 3 * 60 * 1000;

function makeHandlers() {
  return {
    onCode: vi.fn(async () => {}),
    onSessionMissing: vi.fn(),
    onTimeout: vi.fn(async () => {}),
  };
}

function lastChannel(): BroadcastChannelMock {
  const ch = channelInstances[channelInstances.length - 1];
  if (!ch) {
    throw new Error("no BroadcastChannel instance created");
  }
  return ch;
}

describe("useGitLabAuthRelay（跨标签回传归属）", () => {
  let handlers: ReturnType<typeof makeHandlers>;
  let relay: ReturnType<typeof useGitLabAuthRelay>;

  beforeEach(() => {
    handlers = makeHandlers();
    relay = useGitLabAuthRelay(handlers);
    channelInstances.length = 0;
    vi.mocked(loadOAuthState).mockReturnValue({
      gitInstanceId: "g1",
      projectId: null,
      codeVerifier: "v",
      returnPath: "/",
    });
    vi.mocked(clearOAuthState).mockClear();
    mail.claim.mockReturnValue(null);
    mail.clear.mockClear();
  });

  afterEach(() => {
    vi.useRealTimers();
    relay.abandon(); // clear the 3-minute timer, or tests hang.
  });

  it("未 reserve 在飞 state：回传消息被 isOwnGitLabHandoff 拒收，不触发 onCode", () => {
    relay.waitOn(null);
    lastChannel().onmessage!({ data: HANDOFF } as MessageEvent);

    expect(handlers.onCode).not.toHaveBeenCalled();
    expect(handlers.onSessionMissing).not.toHaveBeenCalled();
    expect(handlers.onTimeout).not.toHaveBeenCalled();
  });

  it("reserve 后在飞 state：匹配回传触发 onCode（state 一致）", () => {
    relay.reserve("s1");
    relay.waitOn(null);
    lastChannel().onmessage!({ data: HANDOFF } as MessageEvent);

    expect(handlers.onCode).toHaveBeenCalledWith("c1", "s1", expect.objectContaining({ gitInstanceId: "g1" }));
  });

  it("reserve 的 state 与回传不一致：拒收（防跨标签串流 / 伪造）", () => {
    relay.reserve("other");
    relay.waitOn(null);
    lastChannel().onmessage!({ data: HANDOFF } as MessageEvent);

    expect(handlers.onCode).not.toHaveBeenCalled();
  });

  it("非 gitlab-oauth-code 信封：直接忽略", () => {
    relay.reserve("s1");
    relay.waitOn(null);
    lastChannel().onmessage!({ data: { type: "other" } } as MessageEvent);

    expect(handlers.onCode).not.toHaveBeenCalled();
  });

  it("认领后 session 已丢失：触发 onSessionMissing，不触发 onCode", () => {
    vi.mocked(loadOAuthState).mockReturnValueOnce(null);
    relay.reserve("s1");
    relay.waitOn(null);
    lastChannel().onmessage!({ data: HANDOFF } as MessageEvent);

    expect(handlers.onSessionMissing).toHaveBeenCalledOnce();
    expect(handlers.onCode).not.toHaveBeenCalled();
  });

  it("超时：触发 onTimeout 并清掉在飞 session，之后回传被拒收", async () => {
    vi.useFakeTimers();
    relay.reserve("s1");
    relay.waitOn(null);

    await vi.advanceTimersByTimeAsync(HANDOFF_TIMEOUT_MS);

    expect(handlers.onTimeout).toHaveBeenCalledOnce();
    expect(clearOAuthState).toHaveBeenCalledWith("s1");
    lastChannel().onmessage!({ data: HANDOFF } as MessageEvent);
    expect(handlers.onCode).not.toHaveBeenCalled();
  });

  it("dropPending：清掉在飞 state 对应的 session，并使其后回传不再被认领", () => {
    relay.reserve("s1");
    relay.dropPending();
    expect(clearOAuthState).toHaveBeenCalledWith("s1");
    expect(mail.clear).toHaveBeenCalledWith("s1");

    relay.waitOn(null);
    lastChannel().onmessage!({ data: HANDOFF } as MessageEvent);
    expect(handlers.onCode).not.toHaveBeenCalled();
  });

  it("广播丢失：tab 关闭时从邮箱认领 code，不报超时", async () => {
    vi.useFakeTimers();
    // First claim (on waitOn) misses; the second (on tab close) finds the mailed code.
    mail.claim.mockReturnValueOnce(null).mockReturnValue("c1");
    relay.reserve("s1");
    relay.waitOn({ closed: true } as unknown as Window);

    await vi.advanceTimersByTimeAsync(1000);

    expect(mail.claim).toHaveBeenCalledWith("s1");
    expect(handlers.onCode).toHaveBeenCalledWith("c1", "s1", expect.objectContaining({ gitInstanceId: "g1" }));
    expect(handlers.onTimeout).not.toHaveBeenCalled();
    expect(mail.clear).toHaveBeenCalledWith("s1");
  });

  it("waitOn 时邮箱已有 code：立即认领，不等广播", async () => {
    mail.claim.mockReturnValue("c1");
    relay.reserve("s1");
    relay.waitOn(null);

    await vi.waitFor(() => expect(handlers.onCode).toHaveBeenCalledWith("c1", "s1", expect.anything()));
    expect(handlers.onTimeout).not.toHaveBeenCalled();
  });
});
