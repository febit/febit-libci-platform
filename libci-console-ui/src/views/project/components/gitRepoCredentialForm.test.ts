/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import type { GitRepoCloneCredSlice } from "./quickLinkForm";
import { credentialChangesForUpdate, credentialOutcome, credState } from "./gitRepoCredentialForm";

function slice(): GitRepoCloneCredSlice {
  return {
    urlSsh: undefined,
    urlHttp: undefined,
    urlHttps: undefined,
    sshKeyCredential: { privateKey: "PRIVATE", passphrase: "" },
    passwordCredential: { username: "  bot  ", password: "s3cret" },
  };
}

describe("credentialChangesForUpdate", () => {
  it("keeps both credentials when no mode is selected", () => {
    expect(credentialChangesForUpdate(slice())).toEqual({
      ssh: { op: "keep" },
      password: { op: "keep" },
    });
  });

  it("maps set mode to the full input values", () => {
    const f = slice();
    f.sshMode = "set";
    f.passwordMode = "set";

    expect(credentialChangesForUpdate(f)).toEqual({
      ssh: { op: "set", value: { privateKey: "PRIVATE", passphrase: null } },
      password: { op: "set", value: { username: "bot", password: "s3cret" } },
    });
  });

  it("clears ssh without depending on a clone url", () => {
    const f = slice();
    f.sshMode = "clear";

    expect(credentialChangesForUpdate(f).ssh).toEqual({ op: "clear" });
  });

  it("clears password without depending on a clone url", () => {
    const f = slice();
    f.passwordMode = "clear";

    expect(credentialChangesForUpdate(f).password).toEqual({ op: "clear" });
  });

  it("keeps a non-empty passphrase verbatim", () => {
    const f = slice();
    f.sshMode = "set";
    f.sshKeyCredential.passphrase = "phrase";

    expect(credentialChangesForUpdate(f).ssh).toEqual({
      op: "set",
      value: { privateKey: "PRIVATE", passphrase: "phrase" },
    });
  });

  it("falls back to an empty username when it is absent", () => {
    const f = slice();
    f.passwordMode = "set";
    f.passwordCredential.username = undefined as unknown as string;

    expect(credentialChangesForUpdate(f).password).toEqual({
      op: "set",
      value: { username: "", password: "s3cret" },
    });
  });

  it("handles mixed ssh clear and password set", () => {
    const f = slice();
    f.sshMode = "clear";
    f.passwordMode = "set";

    expect(credentialChangesForUpdate(f)).toEqual({
      ssh: { op: "clear" },
      password: { op: "set", value: { username: "bot", password: "s3cret" } },
    });
  });
});

describe("credState", () => {
  it("shows editors in create mode regardless of mode", () => {
    expect(credState(undefined, false)).toBe("edit");
    expect(credState("clear", false)).toBe("edit");
  });

  it("maps edit-mode state to the three view states", () => {
    expect(credState(undefined, true)).toBe("view");
    expect(credState("set", true)).toBe("edit");
    expect(credState("clear", true)).toBe("removed");
  });
});

describe("credentialOutcome", () => {
  it("skips unchanged credentials", () => {
    expect(credentialOutcome(credentialChangesForUpdate(slice()), true, true)).toEqual({
      ssh: "skipped",
      password: "skipped",
    });
  });

  it("marks successful changes as applied", () => {
    const f = slice();
    f.sshMode = "set";
    f.passwordMode = "set";

    expect(credentialOutcome(credentialChangesForUpdate(f), true, true)).toEqual({
      ssh: "applied",
      password: "applied",
    });
  });

  it("marks only failed changes as failed", () => {
    const f = slice();
    f.sshMode = "set";
    f.passwordMode = "clear";

    expect(credentialOutcome(credentialChangesForUpdate(f), true, false)).toEqual({
      ssh: "applied",
      password: "failed",
    });
  });
});
