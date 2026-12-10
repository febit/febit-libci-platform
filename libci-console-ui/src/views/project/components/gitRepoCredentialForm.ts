/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitRepoPasswordCredentialInput, GitRepoSshKeyCredentialInput } from "@/api/schema";

export type CredMode = "set" | "clear";
export type CredState = "view" | "edit" | "removed";

/** UI state only: undefined = keep, never sent as a wire field. */
export interface CredentialDraftSlice {
  sshKeyCredential: GitRepoSshKeyCredentialInput;
  passwordCredential: GitRepoPasswordCredentialInput;
  sshMode?: CredMode;
  passwordMode?: CredMode;
}

export type CredChange<T> = { op: "keep" } | { op: "set"; value: T } | { op: "clear" };

export interface CredentialSavePlan {
  ssh: CredChange<GitRepoSshKeyCredentialInput>;
  password: CredChange<GitRepoPasswordCredentialInput>;
}

export type CredSaveResult = "applied" | "skipped" | "failed";

export interface CredentialSaveOutcome {
  ssh: CredSaveResult;
  password: CredSaveResult;
}

export function credState(mode: CredMode | undefined, editing: boolean): CredState {
  if (!editing || mode === "set") {
    return "edit";
  }
  return mode === "clear" ? "removed" : "view";
}

function credChange<T>(mode: CredMode | undefined, build: () => T): CredChange<T> {
  if (mode === "set") {
    return { op: "set", value: build() };
  }
  return mode === "clear" ? { op: "clear" } : { op: "keep" };
}

function resultOf(change: CredChange<unknown>, ok: boolean): CredSaveResult {
  if (change.op === "keep") {
    return "skipped";
  }
  return ok ? "applied" : "failed";
}

export function credentialOutcome(
  plan: CredentialSavePlan,
  sshOk: boolean,
  passwordOk: boolean,
): CredentialSaveOutcome {
  return {
    ssh: resultOf(plan.ssh, sshOk),
    password: resultOf(plan.password, passwordOk),
  };
}

export function emptySshKeyCredential(): GitRepoSshKeyCredentialInput {
  return { privateKey: "", passphrase: "" };
}

export function emptyPasswordCredential(username = ""): GitRepoPasswordCredentialInput {
  return { username, password: "" };
}

export function credentialChangesForUpdate(f: CredentialDraftSlice): CredentialSavePlan {
  return {
    ssh: credChange(f.sshMode, () => ({
      privateKey: f.sshKeyCredential.privateKey,
      passphrase: f.sshKeyCredential.passphrase || null,
    })),
    password: credChange(f.passwordMode, () => ({
      username: (f.passwordCredential.username ?? "").trim(),
      password: f.passwordCredential.password,
    })),
  };
}
