/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: a backend error code without error.* copy exposes the English fallback to users; ERROR_META must
// match *Errors.java as parsed live, so re-run `node scripts/gen/error-meta.mjs` after changing the backend enum.
import { describe, expect, it } from "vitest";

import { ERROR_META } from "@/shared/generated/errorMeta";
import { localeModules } from "./localeModules";
import { extractErrorMeta } from "../../scripts/gen/error-meta.mjs";

const codes = Object.keys(ERROR_META);

const errorZh = localeModules.find(m => m.namespace === "error" && m.locale === "zh-CN")?.messages ?? {};
const errorEn = localeModules.find(m => m.namespace === "error" && m.locale === "en-US")?.messages ?? {};

describe("backend error codes match frontend error.* messages", () => {
  it("every backend error code has a zh-CN message", () => {
    const missing = codes.filter(c => !(c in errorZh));
    expect(missing, `以下后端错误码缺 zh-CN 文案（用户将看到英文兜底）：${missing.join(", ")}`).toEqual([]);
  });

  it("every backend error code has an en-US message", () => {
    const missing = codes.filter(c => !(c in errorEn));
    expect(missing, `以下后端错误码缺 en-US 文案：${missing.join(", ")}`).toEqual([]);
  });

  it("zh-CN and en-US error.* keys match", () => {
    const zhKeys = Object.keys(errorZh).sort();
    const enKeys = Object.keys(errorEn).sort();
    expect(zhKeys.length, "错误文案清单不能为空，护栏不能空转").toBeGreaterThan(50);
    expect(zhKeys, "zh-CN 与 en-US 的 error.* 键集合必须一致").toEqual(enKeys);
  });

  it("stays in sync with backend *Errors.java", () => {
    expect(extractErrorMeta()).toEqual(ERROR_META);
  });
});
