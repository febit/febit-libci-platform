/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export function starActionLabel(starred: boolean | undefined, t: (key: string) => string): string {
  return t(starred ? "feat.home.projects.action.unstar.label" : "feat.home.projects.action.star.label");
}
