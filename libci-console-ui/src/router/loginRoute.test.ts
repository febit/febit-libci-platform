/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import { loginRoute } from "@/router/loginRoute";

describe("router/loginRoute", () => {
  it("valid source -> carries redirect", () => {
    expect(loginRoute("/projects/1001")).toEqual({ name: "login", query: { redirect: "/projects/1001" } });
  });

  it("explicit logout (no source) -> no redirect", () => {
    expect(loginRoute()).toEqual({ name: "login" });
  });

  it("invalid source (external / login page) -> no redirect", () => {
    expect(loginRoute("//evil.example.com")).toEqual({ name: "login" });
    expect(loginRoute("/-/sign-in?redirect=/x")).toEqual({ name: "login" });
  });
});
