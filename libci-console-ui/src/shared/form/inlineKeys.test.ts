/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import { canSaveOnEnter } from "./inlineKeys";

const READY = { canWrite: true, dirty: true, saving: false };
const key = (isComposing = false) => ({ isComposing });

describe("shared/form/inlineKeys canSaveOnEnter", () => {
  it("editable, changed, not saving -> allowed", () => {
    expect(canSaveOnEnter(key(), READY)).toBe(true);
  });

  it("during IME composition -> rejected", () => {
    expect(canSaveOnEnter(key(true), READY)).toBe(false);
  });

  it("no permission -> rejected (button blocked by access-decision, keyboard cannot bypass)", () => {
    expect(canSaveOnEnter(key(), { ...READY, canWrite: false })).toBe(false);
  });

  it("field unchanged -> rejected (no-op request would flash a false success)", () => {
    expect(canSaveOnEnter(key(), { ...READY, dirty: false })).toBe(false);
  });

  it("save in flight -> rejected (repeated Enter cannot stack requests)", () => {
    expect(canSaveOnEnter(key(), { ...READY, saving: true })).toBe(false);
  });
});
