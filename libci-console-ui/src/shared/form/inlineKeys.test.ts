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
  it("可以写、有改动、没有在保存 → 允许", () => {
    expect(canSaveOnEnter(key(), READY)).toBe(true);
  });

  it("输入法组合态 → 拒绝", () => {
    expect(canSaveOnEnter(key(true), READY)).toBe(false);
  });

  it("无权限 → 拒绝（按钮已被 access-decision 拦住，键盘也不能绕过）", () => {
    expect(canSaveOnEnter(key(), { ...READY, canWrite: false })).toBe(false);
  });

  it("字段未改动 → 拒绝（no-op 请求还会误闪一次成功）", () => {
    expect(canSaveOnEnter(key(), { ...READY, dirty: false })).toBe(false);
  });

  it("已有保存在飞行中 → 拒绝（连按 Enter 不能堆叠请求）", () => {
    expect(canSaveOnEnter(key(), { ...READY, saving: true })).toBe(false);
  });
});
