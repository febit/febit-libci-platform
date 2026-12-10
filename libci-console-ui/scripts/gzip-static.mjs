#!/usr/bin/env node
/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { readFileSync, statSync, writeFileSync } from "node:fs";
import { extname, join } from "node:path";
import process from "node:process";
import { constants, gzipSync } from "node:zlib";
import { isMain, relTo, ROOT_DIR, walkFiles } from "./lib.mjs";

const DIST_DIR = join(ROOT_DIR, "dist");

const COMPRESSIBLE = new Set([".js", ".mjs", ".css", ".html", ".svg", ".json"]);

const MIN_SIZE = 1024;

export function precompress(dir) {
  const written = [];
  for (const file of walkFiles(dir)) {
    const ext = extname(file);
    if (!COMPRESSIBLE.has(ext)) {
      continue;
    }
    const raw = statSync(file).size;
    if (raw < MIN_SIZE) {
      continue;
    }
    const body = gzipSync(readFileSync(file), { level: constants.Z_BEST_COMPRESSION });
    writeFileSync(`${file}.gz`, body);
    written.push({ file, raw, gz: body.length });
  }
  return written;
}

function report(dir, written) {
  let raw = 0;
  let gz = 0;
  for (const { file, raw: r, gz: c } of written) {
    console.log(`  ${relTo(dir, file)}: ${r} -> ${c} bytes (-${Math.round((1 - c / r) * 100)}%)`);
    raw += r;
    gz += c;
  }
  const suffix = raw > 0 ? ` (-${Math.round((1 - gz / raw) * 100)}%)` : "";
  console.log(`Precompressed ${written.length} file(s): ${raw} -> ${gz} bytes${suffix}`);
}

if (isMain(import.meta.url)) {
  if (!statSync(DIST_DIR, { throwIfNoEntry: false })?.isDirectory()) {
    console.error(`missing artifact: ${DIST_DIR} (run vite build first)`);
    process.exitCode = 1;
  } else {
    report(DIST_DIR, precompress(DIST_DIR));
  }
}
