/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Sensitive inputs must use the shared three-layer anti-autofill setup. Login intentionally asks password managers
// to fill `current-password`; lookup and read-only displays do not edit credentials.
import { describe, expect, it } from "vitest";

import { readSource, relPath, scriptOf, templateOf, walkSource } from "./scan";

const LOGIN_PAGE = "views/auth/LoginPage.vue";
const EXEMPT = new Set([
  LOGIN_PAGE,
  // Token search, not credential editing.
  "views/admin/components/AdminIssuedCredentialLookupModal.vue",
  // Read-only token display.
  "components/runner/RunnerTokenModal.vue",
]);
const SENSITIVE_FIELD_RE = /(?:password|pwd|passphrase|privateKey|secret|token)/i;
// Bound to a UI-facing name, so it cannot be recognised from the field identifier.
const EXTRA_SECRET_INPUTS: readonly (readonly [string, string])[] = [
  ["components/drawer/CiVariableDrawer.vue", "displayValue"],
];

interface Tag {
  text: string;
  start: number;
}

function tagsOf(template: string, name: string): Tag[] {
  const result: Tag[] = [];
  const needle = `<${name}`;
  let cursor = 0;
  while (cursor < template.length) {
    const start = template.indexOf(needle, cursor);
    if (start < 0) {
      break;
    }
    const after = template[start + needle.length];
    if (after !== undefined && !/[\s/>]/.test(after)) {
      cursor = start + needle.length;
      continue;
    }
    let end = start + needle.length;
    let quote: string | null = null;
    for (; end < template.length; end += 1) {
      const ch = template[end];
      if (quote) {
        if (ch === quote) {
          quote = null;
        }
        continue;
      }
      if (ch === '"' || ch === "'") {
        quote = ch;
        continue;
      }
      if (ch === ">") {
        break;
      }
    }
    result.push({ text: template.slice(start, end + 1), start });
    cursor = end + 1;
  }
  return result;
}

describe("autofill guardrails", () => {
  const files = walkSource({ include: /\.vue$/ });
  const byPath = new Map(files.map(file => [relPath(file), file]));

  it("scan covers login and password-change forms", () => {
    expect(byPath.has(LOGIN_PAGE)).toBe(true);
    expect(byPath.has("views/home/Profile.vue")).toBe(true);
  });

  it("password inputs use input-props, readonly guard and form autocomplete=off", () => {
    const violations: string[] = [];
    for (const [path, file] of byPath) {
      if (EXEMPT.has(path)) {
        continue;
      }
      const raw = readSource(file);
      const template = templateOf(file, raw);
      const inputs = tagsOf(template, "NInput").filter(tag => tag.text.includes('type="password"'));
      if (inputs.length === 0) {
        continue;
      }
      if (!/useAutofillGuard\s*\(/.test(scriptOf(file, raw).code)) {
        violations.push(`${path}: missing useAutofillGuard`);
      }
      const forms = tagsOf(template, "NForm");
      for (const input of inputs) {
        if (!input.text.includes("NO_AUTOFILL_PASSWORD_INPUT_PROPS")) {
          violations.push(`${path}: password input missing input-props`);
        }
        if (!input.text.includes(':readonly="noAutofillReadonly"')) {
          violations.push(`${path}: password input missing readonly guard`);
        }
        if (!input.text.includes('@focus="releaseAutofill"')) {
          violations.push(`${path}: password input missing focus release`);
        }
        // Subcomponents render inside a host form; the form-level flag is owned by that host.
        if (forms.length > 0) {
          const form = [...forms].reverse().find(candidate => candidate.start < input.start);
          if (!form || !form.text.includes('autocomplete="off"')) {
            violations.push(`${path}: password input's form missing autocomplete=off`);
          }
        }
      }
    }
    expect(violations, `敏感输入必须三层齐全：\n${violations.join("\n")}`).toEqual([]);
  });

  it("secret inputs with known field names use no-autofill input-props", () => {
    const violations: string[] = [];
    for (const [path, file] of byPath) {
      if (EXEMPT.has(path)) {
        continue;
      }
      const inputs = tagsOf(templateOf(file, readSource(file)), "NInput").filter(
        tag => !tag.text.includes('type="password"'),
      );
      for (const input of inputs) {
        const bound = input.text.match(/(?:v-model:value|:value)="([^"]+)"/)?.[1] ?? "";
        const field = bound.split(".").pop() ?? "";
        if (!SENSITIVE_FIELD_RE.test(field)) {
          continue;
        }
        if (!/NO_AUTOFILL(?:_PASSWORD)?_INPUT_PROPS/.test(input.text)) {
          violations.push(`${path}: ${field} missing input-props`);
        }
      }
    }
    expect(violations, `密钥类输入不得裸露：\n${violations.join("\n")}`).toEqual([]);
  });

  it("secret inputs with unclear field names are registered explicitly", () => {
    const violations: string[] = [];
    for (const [path, marker] of EXTRA_SECRET_INPUTS) {
      const file = byPath.get(path);
      if (!file) {
        violations.push(`${path}: file not found`);
        continue;
      }
      const inputs = tagsOf(templateOf(file, readSource(file)), "NInput").filter(tag => tag.text.includes(marker));
      if (inputs.length === 0) {
        violations.push(`${path}: ${marker} input not found`);
        continue;
      }
      for (const input of inputs) {
        if (!/NO_AUTOFILL(?:_PASSWORD)?_INPUT_PROPS/.test(input.text)) {
          violations.push(`${path}: ${marker} missing input-props`);
        }
      }
    }
    expect(violations, `显式登记的密钥输入不得裸露：\n${violations.join("\n")}`).toEqual([]);
  });
});
