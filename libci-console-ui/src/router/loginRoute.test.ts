/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import { loginRoute } from "@/router/loginRoute";

describe("router/loginRoute", () => {
  it("合法来源 → 携带 redirect 回跳", () => {
    expect(loginRoute("/projects/1001")).toEqual({ name: "login", query: { redirect: "/projects/1001" } });
  });

  it("显式登出（无来源）→ 不带 redirect", () => {
    expect(loginRoute()).toEqual({ name: "login" });
  });

  it("非法来源（外站 / 登录页自身）→ 退化为不带 redirect", () => {
    expect(loginRoute("//evil.example.com")).toEqual({ name: "login" });
    expect(loginRoute("/-/sign-in?redirect=/x")).toEqual({ name: "login" });
  });
});
