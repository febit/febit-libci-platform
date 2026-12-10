/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it, vi } from "vitest";

import { useGitDelegateReauth } from "./useGitDelegateReauth";

interface AuthCallbacks {
  onGranted?: (token: string) => Promise<void> | void;
  onRelayUnavailable?: (reason: "popup-blocked") => void;
}

const mocks = vi.hoisted(() => ({
  gitea: {
    authorize: vi.fn(async () => {}),
    loading: { value: false },
    error: { value: null },
    token: { value: null },
    options: null as AuthCallbacks | null,
  },
  gitLab: {
    authorize: vi.fn(async () => {}),
    loading: { value: false },
    error: { value: null },
    token: { value: null },
    options: null as AuthCallbacks | null,
  },
}));

vi.mock("./useGiteaDelegateAuth", () => ({
  useGiteaDelegateAuth: (options: AuthCallbacks) => {
    mocks.gitea.options = options;
    return mocks.gitea;
  },
}));

vi.mock("./useGitLabDelegateAuth", () => ({
  useGitLabDelegateAuth: (options: AuthCallbacks) => {
    mocks.gitLab.options = options;
    return mocks.gitLab;
  },
}));

describe("composables/useGitDelegateReauth", () => {
  it("reauthorizes the active provider and forwards the granted token", async () => {
    mocks.gitea.authorize.mockClear();
    mocks.gitLab.authorize.mockClear();
    const onGranted = vi.fn();
    const reauth = useGitDelegateReauth({
      projectId: 1,
      gitInstanceId: "7",
      kind: "gitea",
      onGranted,
    });

    await reauth.reauthorize();
    await mocks.gitea.options?.onGranted?.("fresh-token");

    expect(mocks.gitea.authorize).toHaveBeenCalledTimes(1);
    expect(mocks.gitLab.authorize).not.toHaveBeenCalled();
    expect(onGranted).toHaveBeenCalledWith("fresh-token");
  });

  it("rejects reauthorization when no provider is resolved", async () => {
    const reauth = useGitDelegateReauth({
      projectId: 1,
      gitInstanceId: "7",
      kind: null,
    });

    const error = await reauth.reauthorize().catch(e => e);
    expect(error).toMatchObject({ code: "CLIENT_ERROR" });
  });

  it("falls back to inline authorization when the relay is unavailable", async () => {
    mocks.gitLab.authorize.mockClear();
    useGitDelegateReauth({
      projectId: 1,
      gitInstanceId: "7",
      kind: "gitlab",
    });

    await mocks.gitLab.options?.onRelayUnavailable?.("popup-blocked");

    expect(mocks.gitLab.authorize).toHaveBeenCalledWith({ inline: true });
  });
});
