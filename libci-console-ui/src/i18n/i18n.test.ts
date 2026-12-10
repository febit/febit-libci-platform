/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { beforeEach, describe, expect, it } from "vitest";

import i18n, { applyLocale, registerMessages } from "@/i18n";
import { resolveErrorMessage } from "@/shared/i18n/errors";

import { localeModules } from "../test/localeModules";

function collectKeys(obj: unknown, prefix = ""): string[] {
  if (obj === null || typeof obj !== "object") {
    return [];
  }
  return Object.entries(obj as Record<string, unknown>).flatMap(([k, v]) => {
    const key = prefix ? `${prefix}.${k}` : k;
    return v !== null && typeof v === "object" ? collectKeys(v, key) : [key];
  });
}

const bizNamespaces = [...new Set(localeModules.filter(m => m.namespace !== "shared").map(m => m.namespace))];
const sharedZh = localeModules.find(m => m.namespace === "shared" && m.locale === "zh-CN")?.messages ?? {};
const sharedEn = localeModules.find(m => m.namespace === "shared" && m.locale === "en-US")?.messages ?? {};

describe("i18n", () => {
  beforeEach(() => applyLocale("zh-CN"));

  it("默认 locale 为 zh-CN", () => {
    expect(i18n.global.locale.value).toBe("zh-CN");
  });

  it("shared zh 与 en 键结构完全一致", () => {
    expect(collectKeys(sharedEn).sort()).toEqual(collectKeys(sharedZh).sort());
  });

  const keysOf = (ns: string, locale: string): string[] =>
    localeModules
      .filter(m => m.namespace === ns && m.locale === locale)
      .flatMap(m => collectKeys(m.messages))
      .sort();

  it.each(bizNamespaces)("业务层 %s 命名空间 zh/en 键结构一致", ns => {
    expect(keysOf(ns, "en-US")).toEqual(keysOf(ns, "zh-CN"));
  });

  it("index 装配了全部业务命名空间", () => {
    const registered = i18n.global.getLocaleMessage("zh-CN");
    const missing = bizNamespaces.filter(ns => !(ns in registered));
    expect(missing).toEqual([]);
  });

  it("shared 错误码文案按当前 locale 取", () => {
    expect(resolveErrorMessage("AUTH_EXPIRED", "fb")).toBe("登录已过期，请重新登录");
  });

  it("切换 en-US 后 shared 文案变为英文", () => {
    applyLocale("en-US");
    expect(i18n.global.locale.value).toBe("en-US");
    expect(resolveErrorMessage("AUTH_EXPIRED", "fb")).toBe("Session expired, please sign in again");
    expect(i18n.global.t("base.action.save.label")).toBe("Save");
  });

  it("未知 code 回退 fallback", () => {
    expect(resolveErrorMessage("NOT_A_CODE", "fallback")).toBe("fallback");
  });

  it("公共组件字典按 locale 翻译（traceLogViewer 抽样）", () => {
    expect(i18n.global.t("cmp.traceLogViewer.action.reconnect.label")).toBe("重连");
    applyLocale("en-US");
    expect(i18n.global.t("cmp.traceLogViewer.action.reconnect.label")).toBe("Reconnect");
    expect(i18n.global.t("base.action.copy.label")).toBe("Copy");
    expect(i18n.global.t("cmp.state.action.retry.label")).toBe("Retry");
  });

  it("参数化词条渲染（cmp.tableView.count / cmp.traceLogViewer.totalLines）", () => {
    expect(i18n.global.t("cmp.tableView.count", { start: 1, end: 10, total: 100 })).toBe("第 1–10 条 / 共 100 条");
    expect(i18n.global.t("cmp.traceLogViewer.totalLines", { total: 42 })).toBe("共 42 行");
  });

  it("业务词条经 registerMessages 合并进实例且同名键覆写 shared", () => {
    registerMessages("zh-CN", { nav: { dashboard: "工作台" }, base: { action: { save: { label: "业务保存" } } } });
    expect(i18n.global.t("nav.dashboard")).toBe("工作台");
    expect(i18n.global.t("base.action.save.label")).toBe("业务保存");
  });
});
