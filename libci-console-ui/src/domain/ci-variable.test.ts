/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { ciVariableUpsertBody } from "./ci-variable";

describe("ciVariableUpsertBody", () => {
  it("新建变量保留空值（显式写入空值）", () => {
    const body = ciVariableUpsertBody({ key: "A", rawValue: "" });
    expect(body.rawValue).toBe("");
  });

  it("编辑普通变量时保留空值（允许清空）", () => {
    const body = ciVariableUpsertBody({ key: "A", rawValue: "" }, { isMasked: false, isHidden: false });
    expect(body.rawValue).toBe("");
  });

  it("编辑掩码变量且输入为空 → 省略 value，保留原密文", () => {
    const body = ciVariableUpsertBody({ key: "A", rawValue: "", masked: true }, { isMasked: true });
    expect("value" in body).toBe(false);
  });

  it("编辑隐藏变量且输入为空 → 省略 value，否则后端拒绝", () => {
    const body = ciVariableUpsertBody({ key: "A", rawValue: "", hidden: true }, { isHidden: true });
    expect("value" in body).toBe(false);
  });

  it("编辑掩码变量并重新输入 → 提交新值", () => {
    const body = ciVariableUpsertBody({ key: "A", rawValue: "new", masked: true }, { isMasked: true });
    expect(body.rawValue).toBe("new");
  });

  it("不修改原表单对象", () => {
    const form = { key: "A", rawValue: "", masked: true };
    ciVariableUpsertBody(form, { isMasked: true });
    expect(form.rawValue).toBe("");
  });
});
