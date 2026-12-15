/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { expect, test } from "@playwright/test";

test.describe("route guard", () => {
  test("redirects home to sign-in and keeps source", async ({ page }) => {
    await page.goto("/");

    await expect(page).toHaveURL(/\/-\/sign-in/);
    expect(new URL(page.url()).searchParams.get("redirect")).toBe("/");
  });

  test("redirects admin area to sign-in and keeps original path", async ({ page }) => {
    await page.goto("/admin");

    await expect(page).toHaveURL(/\/-\/sign-in/);
    expect(new URL(page.url()).searchParams.get("redirect")).toBe("/admin");
  });
});
