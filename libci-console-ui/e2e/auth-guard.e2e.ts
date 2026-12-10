/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { expect, test } from "@playwright/test";

test.describe("路由守卫", () => {
  test("访问控制台首页 → 登录页，并记录回跳来源", async ({ page }) => {
    await page.goto("/");

    await expect(page).toHaveURL(/\/-\/sign-in/);
    expect(new URL(page.url()).searchParams.get("redirect")).toBe("/");
  });

  test("访问后台区域 → 登录页，回跳来源为原路径", async ({ page }) => {
    await page.goto("/admin");

    await expect(page).toHaveURL(/\/-\/sign-in/);
    expect(new URL(page.url()).searchParams.get("redirect")).toBe("/admin");
  });
});
