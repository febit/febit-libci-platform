/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: error presentation has exactly one exit (useFeedback + useMutation/useFetch presenters), so any
// business-layer self-normalize-then-present bypass silently drops code / retryable / requestId.
import { describe, expect, it } from "vitest";

import { readSource, relPath, walkSource } from "./scan";

// The feedback layer itself (the presenter uses normalizeError and registers naive primitives) is exempt.
const PRESENTER_ALLOWLIST = new Set([
  "layouts/components/FeedbackHost.vue",
  "shared/composables/useFeedback.ts",
  "shared/composables/useMutation.ts",
  "shared/composables/useFetch.ts",
  "components/ui/ActionButton.vue",
  "shared/components/ui/PopConfirm.vue",
  // Part of the presenter chain: lacking a literal `.error` is a false positive.
  "shared/table/source.ts",
  // Internal debug panel talking to browser APIs directly.
  "devkit/components/DevkitFloat.vue",
  // The presenter for pin/reorder, not a bypass.
  "shared/composables/usePinnedRows.ts",
]);

const FETCH_FNS = ["useFetch", "useProjectScopedFetch"];
const FETCH_FN_ALT = FETCH_FNS.join("|");
const FETCH_HANDLE_RE = new RegExp(`const\\s+(\\w+)\\s*=\\s*(?:${FETCH_FN_ALT})(?:<[^()]*>)?\\s*\\(`, "g");
const DISCARDED_FETCH_RE = new RegExp(`^\\s*(?:${FETCH_FN_ALT})(?:<[^()]*>)?\\s*\\(`, "gm");

describe("feedback guardrails", () => {
  const files = walkSource({ include: /\.(?:ts|vue)$/ });

  it("scan covers all of src", () => {
    expect(files.some(file => relPath(file) === "shared/composables/useFeedback.ts")).toBe(true);
    const generic = "const probeFetch = useFetch<{ id: number }>(() => api.find(), { errorsToCaller: true });";
    expect([...generic.matchAll(FETCH_HANDLE_RE)].map(m => m[1])).toEqual(["probeFetch"]);
  });

  it("no bare naive primitives (useNotification/useMessage/useDialog)", () => {
    const violations: string[] = [];
    for (const file of files) {
      const r = relPath(file);
      if (PRESENTER_ALLOWLIST.has(r)) {
        continue;
      }
      const content = readSource(file);
      const bad = content.match(/\buse(Notification|Message|Dialog)\s*\(/g);
      if (bad) {
        violations.push(`${r} → ${[...new Set(bad)].join(", ")}`);
      }
    }
    expect(violations, `裸 naive 原语应在反馈层之外清零：\n${violations.join("\n")}`).toEqual([]);
  });

  it("no NAlert errors or business-layer self-presentation", () => {
    const violations: string[] = [];
    for (const file of files) {
      const r = relPath(file);
      if (PRESENTER_ALLOWLIST.has(r)) {
        continue;
      }
      const content = readSource(file);
      const errorViaNlert =
        content.includes("<NAlert") && (/type="error"/.test(content) || content.includes("normalizeError("));
      const selfNormalizes = content.includes("normalizeError(");
      const selfPresents = content.includes("useFeedback().notify(") || content.includes("useFeedback().message(");
      if (errorViaNlert || (selfNormalizes && selfPresents)) {
        violations.push(r);
      }
    }
    expect(
      violations,
      `错误不得经 NAlert 呈现、业务层不得自己 normalizeError 又自己呈现（应走 useMutation/useFetch presenter + 内联出口）：\n${violations.join("\n")}`,
    ).toEqual([]);
  });

  it("no hand-rolled error feedback", () => {
    const violations: string[] = [];
    for (const file of files) {
      const r = relPath(file);
      if (PRESENTER_ALLOWLIST.has(r)) {
        continue;
      }
      const content = readSource(file);
      // Hand-rolled error copy drops retryable / requestId and drifts from error.{code}.
      const bad = content.match(/\b(?:message|notify)\s*\(\s*\{[^}]*kind:\s*["']error["']/gs);
      if (bad) {
        violations.push(`${r} → 手搓错误提示 ${bad.length} 处`);
      }
    }
    expect(
      violations,
      `错误呈现只能来自 useMutation/useFetch presenter 或内联 error 出口：\n${violations.join("\n")}`,
    ).toEqual([]);
  });

  it("errors are not downgraded to strings", () => {
    const downgraded: string[] = [];
    const rawMessage: string[] = [];
    for (const file of files) {
      const r = relPath(file);
      if (PRESENTER_ALLOWLIST.has(r)) {
        continue;
      }
      const content = readSource(file);
      // normalizeError(...).message loses code / retryable / requestId / cause
      const normalized = content.match(/normalizeError\([^)]*\)\.message/g);
      if (normalized) {
        downgraded.push(`${r} → normalizeError(...).message ${normalized.length} 处`);
      }
      // `= e.message;`: the raw error is stored as state without even normalizing.
      const raw = content.match(/=\s*(?:e|err|error|ex)\.message\s*[;)]/g);
      if (raw) {
        rawMessage.push(`${r} → 存原始 message ${raw.length} 处`);
      }
    }
    expect(
      [...downgraded, ...rawMessage],
      `错误载体必须是 AppError（WidgetState / LcFormErrorTip / presenter 呈现）：\n${[...downgraded, ...rawMessage].join("\n")}`,
    ).toEqual([]);
  });

  it("no unnormalized errors passed to presenter", () => {
    const violations: string[] = [];
    for (const file of files) {
      const r = relPath(file);
      if (PRESENTER_ALLOWLIST.has(r)) {
        continue;
      }
      const bad = readSource(file).match(/notify\([^)]*as AppError\)/g);
      if (bad) {
        violations.push(`${r} → ${bad.length} 处（应先 normalizeError(e)）`);
      }
    }
    expect(violations, `未归一的错误不得直传 presenter：\n${violations.join("\n")}`).toEqual([]);
  });

  it("feedback.message/notify take no literal strings", () => {
    const violations: string[] = [];
    for (const file of files) {
      const r = relPath(file);
      if (PRESENTER_ALLOWLIST.has(r)) {
        continue;
      }
      const content = readSource(file);
      // useFeedback pushes ("info", ...) for any bare string: literals / t() lose the semantic color.
      const bad = content.match(/feedback\.(?:message|notify)\(\s*(?:["'`]|t\(|i18n\.)/g);
      if (bad) {
        violations.push(`${r} → ${bad.length} 处`);
      }
    }
    expect(violations, `反馈必须显式给 kind（传 options），不得传字符串：\n${violations.join("\n")}`).toEqual([]);
  });

  it("no self-presentation in catch blocks", () => {
    const selfPresent = /(?:feedback|useFeedback\(\))\.(?:message|notify)\(/;
    expect(selfPresent.test("feedback.notify(")).toBe(true);
    expect(selfPresent.test("useFeedback().notify(")).toBe(true);

    const violations: string[] = [];
    for (const file of files) {
      const r = relPath(file);
      if (PRESENTER_ALLOWLIST.has(r)) {
        continue;
      }
      const content = readSource(file);
      // Hand-wrapping a request in try/catch and reporting in catch = bypassing the presenter.
      const bad = content.match(new RegExp(`catch[^{]*\\{[^}]*${selfPresent.source}`, "g"));
      if (bad) {
        violations.push(`${r} → ${bad.length} 处`);
      }
    }
    expect(violations, `catch 块内不得直接 feedback 自呈，应改走 useMutation：\n${violations.join("\n")}`).toEqual([]);
  });

  it("errorsToCaller:true errors are rendered", () => {
    const violations: string[] = [];
    for (const file of files) {
      const r = relPath(file);
      if (PRESENTER_ALLOWLIST.has(r)) {
        continue;
      }
      const content = readSource(file);
      // errorsToCaller leaves the error in state.error (no notify): the caller must render it, or nothing shows.
      if (
        content.includes("errorsToCaller: true")
        && !/\.error\b|error\.value|WidgetState|LcFormErrorTip/.test(content)
      ) {
        violations.push(r);
      }
    }
    expect(violations, `errorsToCaller:true 必须配套内联呈现：\n${violations.join("\n")}`).toEqual([]);
  });

  it("errorsToCaller:true handles expose error to template or caller", () => {
    const violations: string[] = [];
    // A file may have several such fetches; a single unrelated `.error` must not excuse all of them.
    for (const file of files) {
      const r = relPath(file);
      if (PRESENTER_ALLOWLIST.has(r)) {
        continue;
      }
      const content = readSource(file);
      for (const match of content.matchAll(FETCH_HANDLE_RE)) {
        const name = match[1]!;
        const snippet = content.slice(match.index!);
        if (!/errorsToCaller:\s*true/.test(snippet.slice(0, 400))) {
          continue;
        }
        const rendered = new RegExp(`(?:${name}\\.error|${name}Error\\b)`).test(content);
        const forwarded = new RegExp(`(?:error|state)\\s*:\\s*${name}\\.error\\b`).test(content);
        if (!rendered && !forwarded) {
          violations.push(`${r} → ${name}.error 未呈现也未上转`);
        }
      }
    }
    expect(violations, `每个 errorsToCaller:true 句柄都要有 error 出口：\n${violations.join("\n")}`).toEqual([]);
  });

  it("settings ref errors show inline in default-branch field", () => {
    const settings = files.find(file => relPath(file) === "views/project/GitRepoHome/SettingsTab.vue");
    expect(settings).toBeDefined();
    const source = readSource(settings!);
    expect(source).not.toMatch(/const\s+\w+\s*=\s*computed\(\(\)\s*=>[^;]*refsFetch\.error/);
    const inline = source.match(/<LcInlineError[^>]*>/)?.[0] ?? "";
    expect(inline).toContain(':error="refsFetch.error.value"');
    expect(inline).toContain(':retry="refsFetch.retry"');
  });

  it("overview refs errors do not replace commits view", () => {
    const overview = files.find(file => relPath(file) === "views/project/GitRepoHome/OverviewTab.vue");
    expect(overview).toBeDefined();
    const source = readSource(overview!);
    expect(source).not.toMatch(/const\s+error\s*=\s*computed\(\(\)\s*=>\s*branchesFetch\.error\.value\s*\?\?/);
    expect(source).toMatch(/active\.value\s*===\s*"commits"/);
  });

  it("feed path errors show inline, not replace list", () => {
    const feed = files.find(file => relPath(file) === "views/home/Landing/FeedWidget.vue");
    expect(feed).toBeDefined();
    const source = readSource(feed!);
    expect(source).not.toMatch(/v-else-if="pathsError"/);
    expect(source).toMatch(/<LcInlineError[^>]*pathsFetch\.error\.value/);
  });

  it("pipeline detail plan errors stay out of page error state", () => {
    const view = files.find(file => relPath(file) === "components/pipeline/PipelineDetailView.vue");
    expect(view).toBeDefined();
    const source = readSource(view!);
    const detailSource = source.slice(source.indexOf("const detail = useFetch"), source.indexOf("const planFetch"));
    expect(detailSource).not.toContain("PipelinesApi.plan");
    expect(source).toMatch(/<LcInlineError[^>]*planFetch\.error\.value/);
  });

  it("avatar meta errors keep the loaded original", () => {
    const drawer = files.find(file => relPath(file) === "components/business/AvatarEditDrawer.vue");
    expect(drawer).toBeDefined();
    const source = readSource(drawer!);
    expect(source).toContain("Promise.allSettled");
    expect(source).toMatch(/original\.status\s*===\s*"rejected"/);
  });

  it("useFetch handles are kept", () => {
    const violations: string[] = [];
    for (const file of files) {
      const r = relPath(file);
      if (PRESENTER_ALLOWLIST.has(r)) {
        continue;
      }
      const content = readSource(file);
      // A bare `useFetch(...)` statement discards the handle: no error presentation is possible at all.
      const discarded = content.match(DISCARDED_FETCH_RE);
      if (discarded) {
        violations.push(`${r} → 丢弃句柄 ${discarded.length} 处`);
      }
    }
    expect(violations, `useFetch 必须保留句柄（fetch.error 才能配套呈现）：\n${violations.join("\n")}`).toEqual([]);
  });

  it("useFetch is not destructured", () => {
    const violations: string[] = [];
    for (const file of files) {
      const r = relPath(file);
      if (PRESENTER_ALLOWLIST.has(r)) {
        continue;
      }
      const content = readSource(file);
      // Destructuring drops the fetch handle, so the naming rule becomes unenforceable.
      if (new RegExp(`\\}\\s*=\\s*(?:${FETCH_FN_ALT})\\b`).test(content)) {
        violations.push(r);
      }
    }
    expect(
      violations,
      `不得解构 useFetch，应保留句柄（fetch.state / fetch.error / fetch.run）：\n${violations.join("\n")}`,
    ).toEqual([]);
  });

  it("no bare permission codes in business layer", () => {
    const violations: string[] = [];
    // The flattened table (domain/) and its reference directory (devkit/) are the legal literal homes.
    const LITERAL_ALLOW = /^(?:domain\/|devkit\/)/;
    for (const file of files) {
      const r = relPath(file);
      if (PRESENTER_ALLOWLIST.has(r) || LITERAL_ALLOW.test(r)) {
        continue;
      }
      const content = readSource(file);
      // A mistyped literal permission code does not error; it silently breaks the check.
      const bad = content.match(
        /(?:memberCode|adminCode)\(\s*["'`](?:project:this:[a-z0-9_-]+(?::[a-z0-9_-]+)*|admin:|perm:)/g,
      );
      if (bad) {
        violations.push(`${r} → ${bad.length} 处`);
      }
    }
    expect(violations, `权限码请用 ProjScope / AdminScope：\n${violations.join("\n")}`).toEqual([]);
  });
});
