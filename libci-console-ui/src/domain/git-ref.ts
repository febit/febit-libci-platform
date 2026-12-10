/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitDataSource, GitRefVO, RefInputKind } from "@/api/schema";
import { isCommitId } from "@/shared/utils/ids";

const PREFIX_HEADS = "refs/heads/";
const PREFIX_TAGS = "refs/tags/";

/** UI and URL values are lowercase; the wire contract uses uppercase enum names. */
export type RefSource = "local" | "remote";

export function gitDataSourceOf(source: RefSource): GitDataSource {
  return source === "remote" ? "REMOTE" : "LOCAL";
}

export function refKindOf(ref?: string | null): RefInputKind {
  if (!ref) {
    return "BRANCH";
  }
  if (ref.startsWith(PREFIX_TAGS)) {
    return "TAG";
  }
  if (ref.startsWith(PREFIX_HEADS)) {
    return "BRANCH";
  }
  return isCommitId(ref) ? "COMMIT" : "BRANCH";
}

export function refLabelOf(ref?: string | null): string {
  if (!ref) {
    return "";
  }
  if (ref.startsWith(PREFIX_HEADS)) {
    return ref.slice(PREFIX_HEADS.length);
  }
  if (ref.startsWith(PREFIX_TAGS)) {
    return ref.slice(PREFIX_TAGS.length);
  }
  return ref;
}

/** `kind` is ignored for refs/ and sha forms; a bare name still needs the right prefix, or a tag is later read as a branch. */
export function fullRefOf(kind: RefInputKind, name: string): string {
  if (name.startsWith("refs/") || isCommitId(name)) {
    return name;
  }
  return kind === "TAG" ? PREFIX_TAGS + name : PREFIX_HEADS + name;
}

/** Hydrated `commit` is optional: prefer its sha, fall back to the ref's own. */
export function refCommitShaOf(ref?: GitRefVO | null): string | null {
  return ref?.commit?.sha ?? ref?.commitSha ?? null;
}
