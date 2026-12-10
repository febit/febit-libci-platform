/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// validation namespace keys must stay identical to zh-CN.ts (guarded by test).
export default {
  consecutiveSpace: "Name cannot contain consecutive spaces",
  derivedSlug: "The name cannot produce a valid slug; please fill it manually",
  duplicate: {
    variableName: "Duplicate variable names; keep only one value per name",
  },
  edge: {
    namespaceName: "Namespace name cannot start or end with a space",
  },
  hyphen: {
    namespaceName: "Namespace name must not consist only of hyphens",
  },
  max: {
    count: "{label} must contain at most {max} items",
    default: "{label} must be at most {max} characters",
    name: "Name must be at most {max} characters",
    namespaceName: "Namespace name must be at most {max} characters",
  },
  min: "{label} must be at least {min} characters",
  pattern: {
    name: "Name must start and end with a letter or digit; only letters, digits, common symbols and a single space allowed",
    namespaceName: "Namespace name allows only letters, digits, spaces and the characters - _ / $ {'{'} {'}'}",
  },
  protectedRef: {
    edgeSpace: "Branch rule cannot start or end with a space",
  },
  ref: {
    commit: "Ref takes a branch, tag, or commit from the list; do not type a commit ID here",
  },
  required: {
    multi: "Please select at least one {label}",
    select: "Please select {label}",
    text: "Please enter {label}",
    variableName: "Please enter a variable name",
  },
  slug: "Path allows only lowercase letters, digits and hyphens, and cannot start or end with a hyphen",
  repoPath:
    "Path allows only lowercase letters, digits, hyphens and slashes; each segment must be non-empty and cannot start or end with a hyphen",
  whitespace: {
    name: "Name cannot contain newlines, tabs, or full-width spaces",
  },
};
