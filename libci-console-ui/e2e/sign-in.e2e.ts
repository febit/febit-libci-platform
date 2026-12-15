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

test.describe("sign-in page", () => {
  test("shows account/password form and dev quick-login entry", async ({ page }) => {
    await page.goto("/-/sign-in");

    await expect(page.getByTestId("login-username")).toBeVisible();
    await expect(page.getByTestId("login-password")).toBeVisible();
    await expect(page.getByTestId("login-submit")).toBeVisible();
    await expect(page.getByTestId("quick-login-submit")).toBeVisible();
  });

  test("empty fields stay on sign-in", async ({ page }) => {
    await page.goto("/-/sign-in");

    await page.getByTestId("login-submit").click();

    await expect(page).toHaveURL(/\/-\/sign-in/);
  });

  test("dev quick-login opens home even when backend is down", async ({ page }) => {
    await page.goto("/-/sign-in");

    await page.getByTestId("quick-login-submit").click();

    await expect(page).toHaveURL(/^http:\/\/[^/]+\/$/);
  });

  test("locale switch works before login and updates html lang", async ({ page }) => {
    await page.goto("/-/sign-in");

    await page.getByTestId("locale-switch").click();
    await page.getByText("English", { exact: true }).click();

    await expect(page.locator("h1")).toHaveText("Sign in");
    await expect(page.locator("html")).toHaveAttribute("lang", "en-US");
  });
});
