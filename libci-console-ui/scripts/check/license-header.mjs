#!/usr/bin/env node
/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// Usage: `node scripts/check/license-header.mjs [--write]`; exit 1 when a header is missing (check mode).
import { extname } from "node:path";
import process from "node:process";
import {
  DEFAULT_SKIP_DIRS,
  LICENSE_HEADER_BLOCK,
  LICENSE_HEADER_VUE,
  parseArgs,
  readText,
  relTo,
  ROOT_DIR,
  walkFiles,
  writeText,
} from "../lib.mjs";

const TARGET_RE = /\.(?:ts|js|mjs|vue|css)$/;
const isTarget = name => TARGET_RE.test(name) && !name.endsWith(".d.ts");

function isLicenseText(text) {
  return text.includes("SPDX-License-Identifier: Apache-2.0") && text.includes("Copyright 2026-present febit.org");
}

/** Shebang must stay first, otherwise executable scripts break. */
function splitShebang(content) {
  const m = content.match(/^#![^\n]*\n/);
  if (!m) {
    return { shebang: "", rest: content };
  }
  return { shebang: m[0], rest: content.slice(m[0].length) };
}

/** Strip the leading comment only when both markers match, so tool comments (e.g. oxlint-disable) survive. */
function stripLeadingLicense(content) {
  let s = content;
  const block = s.match(/^\s*(\/\*[\s\S]*?\*\/)/);
  if (block && isLicenseText(block[1])) {
    s = s.slice(block[0].length);
  }
  s = s.replace(/^(\s*\/\/ (Copyright|SPDX-License-Identifier)[^\n]*\n)+/, "");
  const html = s.match(/^\s*(<!--[\s\S]*?-->)/);
  if (html && isLicenseText(html[1])) {
    s = s.slice(html[0].length);
  }
  return s;
}

function hasBlockHeader(content) {
  const m = content.match(/^\s*(\/\*[\s\S]*?\*\/)/);
  return m != null && isLicenseText(m[1]);
}

function hasVueHeader(content) {
  const m = content.match(/^\s*(<!--[\s\S]*?-->)/);
  return m != null && isLicenseText(m[1]);
}

const args = parseArgs();
const write = args.has("write");
const files = walkFiles(ROOT_DIR, { skipDirs: DEFAULT_SKIP_DIRS, match: (_p, name) => isTarget(name) });
const missing = [];

for (const file of files) {
  const content = readText(file);
  const { shebang, rest } = splitShebang(content);
  const isVue = extname(file) === ".vue";
  if (isVue ? hasVueHeader(rest) : hasBlockHeader(rest)) {
    continue;
  }
  if (write) {
    const next = shebang + (isVue ? LICENSE_HEADER_VUE : LICENSE_HEADER_BLOCK) + stripLeadingLicense(rest);
    if (next !== content) {
      writeText(file, next);
      console.log(`fixed: ${relTo(ROOT_DIR, file)}`);
    }
  } else {
    missing.push(file);
  }
}

if (missing.length) {
  console.error(`缺少许可证头的文件：${missing.length} 个`);
  for (const file of missing) {
    console.error(`  ${relTo(ROOT_DIR, file)}`);
  }
  process.exit(1);
}
console.log(write ? `已处理 ${files.length} 个文件。` : `全部 ${files.length} 个文件均含许可证头。`);
