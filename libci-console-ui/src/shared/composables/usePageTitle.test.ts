/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { EffectScope } from "vue";
import { effectScope } from "vue";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { DEFAULT_TITLE, usePageTitle } from "./usePageTitle";

vi.mock("vue-router", () => ({
  useRoute: () => ({ fullPath: "/current", path: "/current", params: {}, query: {} }),
}));

describe("usePageTitle", () => {
  let scope: EffectScope;

  beforeEach(() => {
    document.title = "";
  });
  afterEach(() => {
    scope?.stop();
  });

  it("appends the site suffix when a title is given", () => {
    scope = effectScope();
    scope.run(() => usePageTitle("Hello"));
    expect(document.title).toBe("Hello | LibCI");
  });

  it("falls back to the default title for empty / null input", () => {
    scope = effectScope();
    scope.run(() => usePageTitle(""));
    expect(document.title).toBe(DEFAULT_TITLE);

    scope = effectScope();
    scope.run(() => usePageTitle(null));
    expect(document.title).toBe(DEFAULT_TITLE);
  });
});
