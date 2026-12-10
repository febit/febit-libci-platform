/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { expect, test } from "@playwright/test";

test.beforeEach(async ({ page }) => {
  await page.route(/\/api\/v1\//, route =>
    route.fulfill({
      status: 404,
      contentType: "application/json",
      body: JSON.stringify({ code: "NOT_FOUND", message: "e2e: api not stubbed" }),
    }),
  );
});

test.describe("登录页", () => {
  test("渲染账号密码表单与开发环境快速登录入口", async ({ page }) => {
    await page.goto("/-/sign-in");

    await expect(page.getByTestId("login-username")).toBeVisible();
    await expect(page.getByTestId("login-password")).toBeVisible();
    await expect(page.getByTestId("login-submit")).toBeVisible();
    await expect(page.getByTestId("quick-login-submit")).toBeVisible();
  });

  test("账号密码为空时不提交，停留在登录页", async ({ page }) => {
    await page.goto("/-/sign-in");

    await page.getByTestId("login-submit").click();

    await expect(page).toHaveURL(/\/-\/sign-in/);
  });

  test("开发环境快速登录进入控制台首页（后端不可用也不阻断）", async ({ page }) => {
    await page.goto("/-/sign-in");

    await page.getByTestId("quick-login-submit").click();

    await expect(page).toHaveURL(/^http:\/\/[^/]+\/$/);
  });

  test("未登录即可切换语言，并同步 html lang", async ({ page }) => {
    await page.goto("/-/sign-in");

    await page.getByTestId("locale-switch").click();
    await page.getByText("English", { exact: true }).click();

    await expect(page.locator("h1")).toHaveText("Sign in");
    await expect(page.locator("html")).toHaveAttribute("lang", "en-US");
  });
});
