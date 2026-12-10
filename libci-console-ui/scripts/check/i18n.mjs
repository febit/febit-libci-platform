#!/usr/bin/env node
/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// Usage: node scripts/check/i18n.mjs [--json=report.json] [--src=/abs/path/to/src] [--fix]
// Exits 1 on missing keys, zh/en structure mismatch or missing backend error entries; other findings are advisory only.
import { existsSync, mkdtempSync, readdirSync, rmSync } from "node:fs";
import { createRequire } from "node:module";
import { tmpdir } from "node:os";
import { join } from "node:path";
import process from "node:process";
import {
  banner,
  DEFAULT_SKIP_DIRS,
  parseArgs,
  readText,
  relTo,
  REPO_ROOT,
  SRC_DIR,
  walkFiles,
  writeText,
} from "../lib.mjs";

const require = createRequire(import.meta.url);

const args = parseArgs();
const SRC = args.get("src", SRC_DIR);
const JSON_OUT = args.get("json");

// Extract the outermost object literal from `export default { ... }`, ignoring imports and comments.
function extractObjectLiteral(code) {
  const m = code.match(/(?:^|\n)\s*export default\b/);
  const start = m ? m.index + m[0].length : 0;
  const from = start;
  const open = code.indexOf("{", from);
  if (open < 0) {
    return null;
  }
  let depth = 0;
  let inStr = false;
  let strCh = "";
  let esc = false;
  for (let i = open; i < code.length; i++) {
    const c = code[i];
    if (inStr) {
      if (esc) {
        esc = false;
      } else if (c === "\\") {
        esc = true;
      } else if (c === strCh) {
        inStr = false;
      }
      continue;
    }
    if (c === '"' || c === "'" || c === "`") {
      inStr = true;
      strCh = c;
      continue;
    }
    if (c === "{") {
      depth++;
    } else if (c === "}") {
      depth--;
      if (depth === 0) {
        return code.slice(open, i + 1);
      }
    }
  }
  return null;
}

function loadLocale(file) {
  const code = readText(file);
  const lit = extractObjectLiteral(code);
  if (!lit) {
    throw new Error(`无法解析 locale 对象: ${file}`);
  }
  // Require a temporary .cjs file instead of new Function, which the no-new-func lint rule bans.
  const dir = mkdtempSync(join(tmpdir(), "i18n-"));
  const tmp = join(dir, "locale.cjs");
  writeText(tmp, `module.exports = ${lit};`);
  try {
    return require(tmp);
  } finally {
    rmSync(dir, { recursive: true, force: true });
  }
}

function collectKeys(obj, prefix = "", out = new Set()) {
  for (const [k, v] of Object.entries(obj)) {
    const key = prefix ? `${prefix}.${k}` : k;
    if (v !== null && typeof v === "object" && !Array.isArray(v)) {
      collectKeys(v, key, out);
    } else {
      out.add(key);
    }
  }
  return out;
}

const BIZ_DIR = join(SRC, "i18n");
const SHARED_LOCALE_FILES = {
  zh: join(SRC, "shared/i18n/locales/zh-CN.ts"),
  en: join(SRC, "shared/i18n/locales/en-US.ts"),
};

// A module exports only its namespace subtree: prepend the namespace directory name to restore the full key.
// Namespaces may split into per-domain subdirectories (entity/jobSpec/zh-CN.ts); both depths are discovered.
function businessLocaleFiles(lang) {
  const out = [];
  for (const ns of readdirSync(BIZ_DIR, { withFileTypes: true })) {
    if (!ns.isDirectory()) {
      continue;
    }
    const nsDir = join(BIZ_DIR, ns.name);
    const flat = join(nsDir, `${lang}.ts`);
    if (existsSync(flat)) {
      out.push([ns.name, flat]);
      continue;
    }
    for (const group of readdirSync(nsDir, { withFileTypes: true })) {
      if (!group.isDirectory()) {
        continue;
      }
      const file = join(nsDir, group.name, `${lang}.ts`);
      if (existsSync(file)) {
        out.push([ns.name, file]);
      }
    }
  }
  return out;
}

const zhKeys = new Set();
const enKeys = new Set();
for (const [ns, f] of businessLocaleFiles("zh-CN")) {
  collectKeys(loadLocale(f), ns, zhKeys);
}
for (const [ns, f] of businessLocaleFiles("en-US")) {
  collectKeys(loadLocale(f), ns, enKeys);
}
collectKeys(loadLocale(SHARED_LOCALE_FILES.zh), "", zhKeys);
collectKeys(loadLocale(SHARED_LOCALE_FILES.en), "", enKeys);

const SKIP_DIRS = new Set([...DEFAULT_SKIP_DIRS, "__repro__"]);
// Locale files use their Chinese text as the entry itself: skip them or every entry is reported as hardcoded.
const isLocaleFile = p => p.includes("/locales/") || /\/i18n\/(?:[^/]+\/)+(?:zh-CN|en-US)\.ts$/.test(p);
// Generated d.ts artifacts contain no business references.
const isGenerated = p => /(?:auto-imports|components|icons)\.d\.ts$/.test(p);

const TRANSLATION_CALLS = ["$t", "$tc", "rt", "tc", "i18n.global.t", "i18n.global.tc", "t"];
const CALL_ALT = TRANSLATION_CALLS.map(name => name.replace(/\./g, "\\.")).join("|");
const QUOTE = "(['\"`])";
const KEY_CALL = new RegExp(`\\b(?:${CALL_ALT})\\(\\s*${QUOTE}([^'"\`]+)\\1`, "g");
const RESOLVE = /resolveErrorMessage\(\s*(['"`])([^'"`]+)\1/g;
// Dynamic prefix: t('prefix.' + var) or t(`prefix.${var}`) -- record the prefix as a fallback for the "is used" check.
const DYN_PREFIX = new RegExp(`\\b(?:${CALL_ALT})\\(\\s*${QUOTE}([^'"\`]*?)(?:\\$\\{|\\+)`, "g");

// Bare string that looks like an i18n key; URLs and paths (containing :// or /) are excluded.
const KEY_CANDIDATE = /^[a-z][a-zA-Z0-9]*(?:\.[a-zA-Z][a-zA-Z0-9]*)+$/;
// Only config fields explicitly named `*Key` are treated as i18n key references; generic string literals are not.
const CONFIG_KEY_FIELD = /\b[A-Za-z][\w]*Key\s*:\s*(['"`])([^'"`]+)\1/g;
// Every segment must be camelCase starting lowercase.
const KEY_NAMING = /^[a-z][a-zA-Z0-9]*(?:\.[a-z][a-zA-Z0-9]*)*$/;

// Matches tokens equal to a defined key exactly, so nested quotes (aria-label="t(cond ? 'a' : 'b')") do not hide the inner key.
const DOT_TOKEN = /[\w$]+(\.[\w$]+)+/g;

const literalRefs = new Set();
const errorCodes = new Set();
const dynamicPrefixes = new Set();
// A bare string counts as a key reference only when its first segment is a known namespace, or property paths look like keys.
const topNamespaces = new Set([...zhKeys, ...enKeys].map(k => k.split(".")[0]));
const keyCandidateRefs = new Set();
const keyLikeRefs = new Set();

const sourceFiles = walkFiles(SRC, {
  skipDirs: SKIP_DIRS,
  match: (p, name) => /\.(?:vue|ts|tsx)$/.test(name) && !isLocaleFile(p) && !isGenerated(p),
});
const hardcoded = []; // { file, line, text }

const HAN = /[\u4E00-\u9FFF]/;
const STR_LIT = /(['"`])((?:\\.|(?!\1).)*)\1/g;

for (const file of sourceFiles) {
  const content = readText(file);
  // Test files are excluded from both checks: their t() keys are dynamically registered fixtures.
  const isTest = /\.(?:test|spec)\.[cm]?tsx?$/.test(file);
  if (!isTest) {
    for (const m of content.matchAll(KEY_CALL)) {
      literalRefs.add(m[2]);
    }
    for (const m of content.matchAll(RESOLVE)) {
      errorCodes.add(m[2]);
    }
    for (const m of content.matchAll(DYN_PREFIX)) {
      if (m[2]) {
        dynamicPrefixes.add(m[2]);
      }
    }
    for (const m of content.matchAll(DOT_TOKEN)) {
      if (zhKeys.has(m[0])) {
        keyLikeRefs.add(m[0]);
      }
    }
  }

  // Hardcoded Chinese: scan string literals line by line, stripping trailing // comment noise.
  const lines = content.split("\n");
  lines.forEach((line, idx) => {
    const codeOnly =
      line.includes("//") && !line.includes("http://") && !line.includes("https://")
        ? line.slice(0, line.indexOf("//"))
        : line;
    if (!isTest) {
      for (const cm of codeOnly.matchAll(CONFIG_KEY_FIELD)) {
        const text = cm[2];
        if (KEY_CANDIDATE.test(text) && topNamespaces.has(text.split(".")[0])) {
          keyCandidateRefs.add(text);
        }
      }
    }
    for (const sm of codeOnly.matchAll(STR_LIT)) {
      const text = sm[2];
      if (HAN.test(text) && !isTest) {
        hardcoded.push({ file: relTo(SRC, file), line: idx + 1, text });
      }
    }
  });
}

// error.* keys are triggered at runtime by resolveErrorMessage(code); static analysis cannot prove them used, so skip them.
const errorKeys = [...zhKeys].filter(k => k.startsWith("error.")).sort();

const deadKeys = [];
for (const key of [...zhKeys].sort()) {
  if (key.startsWith("error.")) {
    continue;
  }
  if (literalRefs.has(key)) {
    continue;
  }
  if (keyLikeRefs.has(key)) {
    continue;
  }
  if (keyCandidateRefs.has(key)) {
    continue;
  }
  if ([...dynamicPrefixes].some(p => key.startsWith(p))) {
    continue;
  }
  deadKeys.push(key);
}

const enOnlyKeys = [...enKeys].filter(k => !zhKeys.has(k)).sort();

const allDefined = new Set([...zhKeys, ...enKeys]);
// `*Key` config fields are explicit key contracts and must be checked for missing translations.
const referencedKeys = new Set([...literalRefs, ...keyCandidateRefs]);
for (const code of errorCodes) {
  referencedKeys.add(`error.${code}`);
}

const missingKeys = [...referencedKeys]
  .filter(k => !allDefined.has(k) && ![...dynamicPrefixes].some(p => k.startsWith(p)))
  .sort();
const missingHigh = missingKeys.filter(k => literalRefs.has(k));
const missingMed = missingKeys.filter(k => !literalRefs.has(k));

// Exempt prefixes mirror backend identifiers verbatim; keys containing ${} are assembled at runtime and are not checked.
const NAMING_EXEMPT = ["enum.", "error.", "feat.systemInfo.category.", "feat.systemInfo.connectivity."];
const namingViolations = [...new Set([...allDefined, ...referencedKeys])]
  .filter(k => !NAMING_EXEMPT.some(p => k.startsWith(p)) && !k.includes("${") && !KEY_NAMING.test(k))
  .sort();

// Button copy must land on a semantic leaf: action.{动作}.label / tooltip, never a bare leaf under action.*.
const ACTION_SEMANTIC_LEAVES = new Set([
  "label",
  "tooltip",
  "title",
  "hint",
  "desc",
  "message",
  "placeholder",
  "aria",
  "confirm",
]);
// action under props/filters is a data field, not an action group.
const NON_ACTION_PARENT = /(^|\.)(props|filters)(\.|$)/;
const bareActionLeaves = [...allDefined]
  .filter(k => {
    const at = k.lastIndexOf(".action.");
    if (at < 0) {
      return false;
    }
    const parent = k.slice(0, at);
    if (NON_ACTION_PARENT.test(parent)) {
      return false;
    }
    const parts = k.slice(at + ".action.".length).split(".");
    return parts.length === 1 || (parts.length === 2 && !ACTION_SEMANTIC_LEAVES.has(parts[1]));
  })
  .sort();

function groupByNs(keys) {
  const map = new Map();
  for (const k of keys) {
    const ns = k.includes(".") ? k.slice(0, k.indexOf(".")) : "(root)";
    if (!map.has(ns)) {
      map.set(ns, []);
    }
    map.get(ns).push(k);
  }
  return map;
}

banner("i18n 审计报告");
console.log(` 扫描目录 : ${SRC}`);
console.log(` 源文件数 : ${sourceFiles.length}`);
console.log(` 定义 key : zh=${zhKeys.size}  en=${enKeys.size}`);
console.log(` 引用 key : ${referencedKeys.size}（t() 字面量 + resolveErrorMessage 推导的 error.*）`);
console.log("");

console.log(`【0】引用但未定义（运行时静默回退，最高优先级）: ${missingKeys.length} 个`);
console.log(`  · 高置信（t() 字面量引用）: ${missingHigh.length}`);
for (const k of missingHigh) {
  console.log(`      - ${k}`);
}
console.log(`  · 中置信（裸字符串 key / 错误码推导，可能含属性路径误判）: ${missingMed.length}`);
for (const k of missingMed) {
  console.log(`      - ${k}`);
}
if (!missingKeys.length) {
  console.log("  ✅ 无");
}

console.log("");
console.log(`【1】死词条（定义了但未被引用）: ${deadKeys.length} 个`);
console.log(
  "  （error.* 错误码为运行时契约，由 resolveErrorMessage(code) 动态触发，"
    + `不计入；error 共定义 ${errorKeys.length} 个）`,
);
if (deadKeys.length) {
  const g = groupByNs(deadKeys);
  for (const [ns, ks] of g) {
    console.log(`  · ${ns} (${ks.length})`);
  }
  for (const k of deadKeys) {
    console.log(`      - ${k}`);
  }
} else {
  console.log("  ✅ 无");
}

console.log("");
console.log("【2】键结构不一致（zh ↔ en）");
const zhOnly = [...zhKeys].filter(k => !enKeys.has(k)).sort();
if (zhOnly.length) {
  console.log(`  · zh 有 / en 缺: ${zhOnly.length}`);
  for (const k of zhOnly) {
    console.log(`      - ${k}`);
  }
} else {
  console.log("  · zh 有 / en 缺: ✅ 无");
}
if (enOnlyKeys.length) {
  console.log(`  · en 有 / zh 缺: ${enOnlyKeys.length}`);
  for (const k of enOnlyKeys) {
    console.log(`      - ${k}`);
  }
} else {
  console.log("  · en 有 / zh 缺: ✅ 无");
}

console.log("");
console.log(`【3】疑似硬编码中文（启发式，需人工确认）: ${hardcoded.length} 处`);
if (hardcoded.length) {
  const seen = new Map();
  for (const h of hardcoded) {
    const id = `${h.file} :: ${h.text}`;
    if (!seen.has(id)) {
      seen.set(id, { ...h, lines: [h.line] });
    } else {
      seen.get(id).lines.push(h.line);
    }
  }
  const list = [...seen.values()].sort((a, b) => a.file.localeCompare(b.file));
  for (const h of list) {
    console.log(`  · ${h.file}:${h.lines.join(",")}  ${JSON.stringify(h.text)}`);
  }
  console.log("  ⚠ 含中文注释/变量名/路径等噪声，请人工甄别是否应走 i18n");
}

console.log("");
console.log(`【4】命名规范（段须小写开头 camelCase）: ${namingViolations.length} 个`);
if (namingViolations.length) {
  for (const k of namingViolations) {
    console.log(`  · ${k}`);
  }
} else {
  console.log("  ✅ 无（注意：语义/命名空间不当无法机械检测）");
}

console.log("");
console.log("=".repeat(72));

// A bare @ must be wrapped as {'...'}: vue-i18n reads it as a linked message (@:) and fails. --fix rewrites in place.
const FIX = args.has("fix");
const localeFiles = [
  ...businessLocaleFiles("zh-CN").map(([, f]) => f),
  ...businessLocaleFiles("en-US").map(([, f]) => f),
  SHARED_LOCALE_FILES.zh,
  SHARED_LOCALE_FILES.en,
];

function wrapAt(s) {
  const literals = [];
  let t = s.replace(/\{\s*'[^']*'\s*\}/g, m => {
    literals.push(m);
    return `\x00${literals.length - 1}\x00`;
  });
  t = t.replace(/[\w.:-]*@[\w.:-]*/g, m => `{'${m}'}`);
  return t.replace(/\0(\d+)\0/g, (_, i) => literals[i]);
}

const bareAt = [];
let fixCount = 0;
for (const file of localeFiles) {
  const code = readText(file);
  const lines = code.split("\n");
  let changed = false;
  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    // Import lines are skipped so module paths are not treated as messages.
    if (line.trimStart().startsWith("import") || line.includes('from "@/')) {
      continue;
    }
    const newLine = line.replace(/(:\s*")([^"@]*@[^"]*)(")/g, (full, pre, val, post) => {
      const fixed = wrapAt(val);
      if (fixed !== val) {
        bareAt.push({ file: relTo(SRC, file), line: i + 1, text: val });
        return pre + fixed + post;
      }
      return full;
    });
    if (newLine !== line) {
      changed = true;
      lines[i] = newLine;
    }
  }
  if (changed) {
    fixCount++;
    if (FIX) {
      writeText(file, lines.join("\n"));
    }
  }
}

console.log("");
console.log(`【5】裸 @ 链接格式风险（vue-i18n 编译会误报 Invalid linked format）: ${bareAt.length} 处`);
if (bareAt.length) {
  for (const b of bareAt) {
    console.log(`  · ${b.file}:${b.line}  ${JSON.stringify(b.text)}`);
  }
  console.log(
    FIX ? `  🛠 已原地修复 ${fixCount} 个文件` : "  ⚠ 加 --fix 可原地修复（node scripts/check/i18n.mjs --fix）",
  );
} else {
  console.log("  ✅ 无");
}

console.log("");
console.log("=".repeat(72));

// Every code of a UI-facing error enum needs an error.<CODE> entry (zh + en); otherwise resolveErrorMessage returns the raw backend message.
const backendRoot = REPO_ROOT;
const UI_ERROR_ENUMS = [
  {
    name: "GiteaErrors",
    file: join(backendRoot, "libci-console/src/main/java/org/febit/libci/platform/console/util/GiteaErrors.java"),
  },
  {
    name: "RealtimeRpcErrors",
    file: join(
      backendRoot,
      "libci-console/src/main/java/org/febit/libci/platform/console/realtime/handlers/RealtimeRpcErrors.java",
    ),
  },
];
const ENUM_CONST = /^\s*([A-Z][A-Z0-9_]{2,})\s*\(/gm;

const missingErrorEntries = [];
console.log("");
console.log("【6】后端 UI 错误码 ↔ 前端 error 词条");
for (const spec of UI_ERROR_ENUMS) {
  if (!existsSync(spec.file)) {
    // Fail closed: a renamed/moved backend enum would otherwise disable this gate silently.
    console.log(`  · ${spec.name}: ❌ 源文件缺失（${spec.file}）`);
    missingErrorEntries.push(`【6】${spec.name}: 源文件缺失 ${spec.file}`);
    continue;
  }
  const src = readText(spec.file);
  const codes = [...new Set([...src.matchAll(ENUM_CONST)].map(m => m[1]))].sort();
  const missing = codes.filter(c => !zhKeys.has(`error.${c}`) || !enKeys.has(`error.${c}`));
  if (!missing.length) {
    console.log(`  · ${spec.name}: ✅ ${codes.length} 个码词条齐全`);
    continue;
  }
  console.log(`  · ${spec.name}: 缺词条 ${missing.length} 个`);
  for (const c of missing) {
    console.log(`      - error.${c}`);
    missingErrorEntries.push(`error.${c}`);
  }
}

console.log("");
console.log(`【7】action 下直挂字符串叶子（按钮文案须落到语义位）: ${bareActionLeaves.length} 个`);
for (const k of bareActionLeaves) {
  console.log(`  · ${k}`);
}

if (JSON_OUT) {
  writeText(
    JSON_OUT,
    JSON.stringify(
      {
        missingHigh,
        missingMed,
        deadKeys,
        zhOnly,
        enOnlyKeys,
        namingViolations,
        hardcoded,
        missingErrorEntries,
        bareActionLeaves,
      },
      null,
      2,
    ),
  );
  console.log(` 报告已写出: ${JSON_OUT}`);
}

const failures = [];
if (missingKeys.length) {
  failures.push(`引用但未定义 ${missingKeys.length} 个（见【0】高/中置信）`);
}
if (zhOnly.length || enOnlyKeys.length) {
  failures.push(`zh ↔ en 键结构不一致 zh-only ${zhOnly.length} / en-only ${enOnlyKeys.length}（见【2】）`);
}
if (missingErrorEntries.length) {
  failures.push(`后端 UI 错误码缺前端词条 ${missingErrorEntries.length} 个（见【6】）`);
}
if (bareActionLeaves.length) {
  failures.push(`action 下直挂字符串叶子 ${bareActionLeaves.length} 个（见【7】）`);
}

if (failures.length) {
  console.log("");
  for (const failure of failures) {
    console.log(`❌ ${failure}`);
  }
  process.exitCode = 1;
}
