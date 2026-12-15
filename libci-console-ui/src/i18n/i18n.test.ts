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

  it("default locale is zh-CN", () => {
    expect(i18n.global.locale.value).toBe("zh-CN");
  });

  it("shared zh and en key structures match", () => {
    expect(collectKeys(sharedEn).sort()).toEqual(collectKeys(sharedZh).sort());
  });

  const keysOf = (ns: string, locale: string): string[] =>
    localeModules
      .filter(m => m.namespace === ns && m.locale === locale)
      .flatMap(m => collectKeys(m.messages))
      .sort();

  it.each(bizNamespaces)("business %s namespace zh/en keys match", ns => {
    expect(keysOf(ns, "en-US")).toEqual(keysOf(ns, "zh-CN"));
  });

  it("index registers all business namespaces", () => {
    const registered = i18n.global.getLocaleMessage("zh-CN");
    const missing = bizNamespaces.filter(ns => !(ns in registered));
    expect(missing).toEqual([]);
  });

  it("shared error messages follow current locale", () => {
    expect(resolveErrorMessage("AUTH_EXPIRED", "fb")).toBe("登录已过期，请重新登录");
  });

  it("switching to en-US gives English shared messages", () => {
    applyLocale("en-US");
    expect(i18n.global.locale.value).toBe("en-US");
    expect(resolveErrorMessage("AUTH_EXPIRED", "fb")).toBe("Session expired, please sign in again");
    expect(i18n.global.t("base.action.save.label")).toBe("Save");
  });

  it("unknown code falls back", () => {
    expect(resolveErrorMessage("NOT_A_CODE", "fallback")).toBe("fallback");
  });

  it("common component dictionary translated by locale (traceLogViewer sample)", () => {
    expect(i18n.global.t("cmp.traceLogViewer.action.reconnect.label")).toBe("重连");
    applyLocale("en-US");
    expect(i18n.global.t("cmp.traceLogViewer.action.reconnect.label")).toBe("Reconnect");
    expect(i18n.global.t("base.action.copy.label")).toBe("Copy");
    expect(i18n.global.t("cmp.state.action.retry.label")).toBe("Retry");
  });

  it("parameterized message rendering (cmp.tableView.count / cmp.traceLogViewer.totalLines)", () => {
    expect(i18n.global.t("cmp.tableView.count", { start: 1, end: 10, total: 100 })).toBe("第 1–10 条 / 共 100 条");
    expect(i18n.global.t("cmp.traceLogViewer.totalLines", { total: 42 })).toBe("共 42 行");
  });

  it("registerMessages merges business messages and overrides shared keys", () => {
    registerMessages("zh-CN", { nav: { dashboard: "工作台" }, base: { action: { save: { label: "业务保存" } } } });
    expect(i18n.global.t("nav.dashboard")).toBe("工作台");
    expect(i18n.global.t("base.action.save.label")).toBe("业务保存");
  });
});
