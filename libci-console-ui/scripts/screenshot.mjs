/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { chromium } from "@playwright/test";
import { mkdirSync } from "node:fs";
import { join } from "node:path";
import { isMain, parseArgs, REPO_ROOT } from "./lib.mjs";

const VIEWPORT = { width: 1280, height: 800 };
const SETTLE_MS = 1500;
const PROJECT = "/projects/demo/platform/ci/libci/-";

async function openPipelineDetail(page) {
  const enter = page.locator(".libci-pipeline-card__enter").first();
  await enter.waitFor({ timeout: 15000 });
  await enter.click();
  await page.waitForTimeout(SETTLE_MS);
}

async function openFirstRepo(page) {
  const enter = page.getByText("进入仓库", { exact: true }).first();
  await enter.waitFor({ timeout: 15000 });
  await enter.click();
  await page.waitForTimeout(SETTLE_MS);
}

async function openTriggerDrawer(page) {
  await page.getByText("触发流水线", { exact: true }).click();
  await page.waitForTimeout(SETTLE_MS);
}

async function selectSystemRunnerScope(page) {
  await page.getByText("系统", { exact: true }).first().click();
  await page.waitForTimeout(SETTLE_MS);
}

const PAGES = [
  { name: "00-sign-in", path: "/-/sign-in", public: true, full: true },
  { name: "10-home", path: "/" },
  { name: "20-project-overview", path: PROJECT },
  { name: "30-pipelines", path: `${PROJECT}/pipelines` },
  { name: "31-pipeline-detail", path: `${PROJECT}/pipelines`, actions: [openPipelineDetail] },
  { name: "40-jobs", path: `${PROJECT}/jobs` },
  { name: "50-git-repos", path: `${PROJECT}/git-repos` },
  { name: "51-git-repo-detail", path: `${PROJECT}/git-repos`, actions: [openFirstRepo] },
  { name: "52-trigger-pipeline", path: `${PROJECT}/git-repos`, actions: [openFirstRepo, openTriggerDrawer] },
  { name: "60-members", path: `${PROJECT}/members` },
  { name: "61-ci-variables", path: `${PROJECT}/ci-variables` },
  { name: "62-project-runners", path: `${PROJECT}/runners`, actions: [selectSystemRunnerScope] },
  { name: "70-admin-overview", path: "/admin" },
  { name: "71-admin-projects", path: "/admin/-/projects" },
  { name: "72-admin-git-instances", path: "/admin/-/git-instances" },
  { name: "73-admin-runners", path: "/admin/-/runners" },
  { name: "74-admin-system", path: "/admin/-/system" },
];

function contentClip(page) {
  return page.evaluate(() => {
    const viewportWidth = document.documentElement.clientWidth;
    const viewportHeight = document.documentElement.clientHeight;
    const contentBottom = [...document.body.querySelectorAll("*")]
      .filter(el => {
        const style = getComputedStyle(el);
        if (style.display === "none" || style.visibility === "hidden") {
          return false;
        }
        const rect = el.getBoundingClientRect();
        if (rect.width < 8 || rect.height < 6 || rect.left < 250 || rect.left >= viewportWidth) {
          return false;
        }
        const hasText = [...el.childNodes].some(node => node.nodeType === Node.TEXT_NODE && node.textContent.trim());
        return hasText || el.matches("img, svg, canvas");
      })
      .reduce((bottom, el) => Math.max(bottom, el.getBoundingClientRect().bottom), 0);
    return {
      x: 0,
      y: 0,
      width: viewportWidth,
      height: Math.max(360, Math.min(viewportHeight, Math.ceil(contentBottom + 48))),
    };
  });
}

async function openPage(page, baseUrl, entry, user, password) {
  const url = `${baseUrl}${entry.path}`;
  await page.goto(url, { waitUntil: "domcontentloaded", timeout: 30000 });
  if (entry.public || !page.url().includes("sign-in")) {
    return;
  }
  await page.locator('[data-test="login-username"] input').fill(user);
  await page.locator('[data-test="login-password"] input').fill(password);
  await page.locator('[data-test="login-submit"]').click();
  await page.waitForURL(target => !target.pathname.includes("sign-in"), { timeout: 20000 });
  await page.goto(url, { waitUntil: "domcontentloaded", timeout: 30000 });
}

export async function capture({
  baseUrl = "http://localhost:8060",
  out = join(REPO_ROOT, "quickstart", "screenshots"),
  user = "admin",
  password = "admin",
} = {}) {
  try {
    const response = await fetch(baseUrl);
    if (!response.ok) {
      throw new Error(`HTTP ${response.status}`);
    }
  } catch (error) {
    throw new Error(`Cannot reach ${baseUrl}: ${error.message}. Start quickstart first: see quickstart/README.md`);
  }

  mkdirSync(out, { recursive: true });
  const browser = await chromium.launch({
    channel: "chrome",
    headless: true,
    args: ["--no-sandbox", "--disable-dev-shm-usage"],
  });
  const context = await browser.newContext({ viewport: VIEWPORT, deviceScaleFactor: 1, locale: "zh-CN" });
  const page = await context.newPage();
  const files = [];

  try {
    for (const entry of PAGES) {
      try {
        await openPage(page, baseUrl, entry, user, password);
        await page.waitForTimeout(SETTLE_MS);
        for (const action of entry.actions ?? []) {
          await action(page);
        }
        const clip = entry.full ? { x: 0, y: 0, ...VIEWPORT } : await contentClip(page);
        const file = join(out, `${entry.name}.png`);
        await page.screenshot({ path: file, clip });
        files.push(file);
        console.log(`${entry.name.padEnd(22)} ${clip.width}x${clip.height}  ${page.url()}`);
      } catch (error) {
        throw new Error(`Screenshot "${entry.name}" failed: ${error.message}`, { cause: error });
      }
    }
  } finally {
    await browser.close();
  }
  return files;
}

async function main() {
  const args = parseArgs();
  await capture({
    baseUrl: args.get("base-url", "http://localhost:8060"),
    out: args.get("out", join(REPO_ROOT, "quickstart", "screenshots")),
    user: args.get("user", "admin"),
    password: args.get("password", "admin"),
  });
}

if (isMain(import.meta.url)) {
  main().catch(error => {
    console.error(error);
    process.exitCode = 1;
  });
}
