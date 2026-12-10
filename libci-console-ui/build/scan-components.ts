/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { basename, join } from "node:path";
import { readDir, walkFiles } from "../scripts/lib.mjs";

type DirEntry = ReturnType<typeof readDir>[number];
type ComponentEntry = [string, string];

interface ComponentScan {
  components: Record<string, ComponentEntry[]>;
  globsExclude: string[];
  dirs: string[];
  absDirs: string[];
}

function hasIndexVue(entries: DirEntry[]): boolean {
  return entries.some(entry => entry.isFile() && entry.name === "index.vue");
}

/** 含 index.vue 的目录视为「目录组件」，不再下探其子目录。 */
export function scanComponents(srcDir: string, dirNames: string[]): ComponentScan {
  const components: Record<string, ComponentEntry[]> = {};
  const globsExclude: string[] = [];
  const visit = (absDir: string, relDir: string): void => {
    const entries = readDir(absDir);
    if (hasIndexVue(entries)) {
      components[`@/${relDir}/index.vue`] = [["default", basename(absDir)]];
      globsExclude.push(`src/${relDir}/**/!(index).vue`);
      return;
    }
    for (const entry of entries) {
      if (entry.isDirectory()) {
        visit(join(absDir, entry.name), `${relDir}/${entry.name}`);
      } else if (entry.isFile() && entry.name.endsWith(".vue")) {
        components[`@/${relDir}/${entry.name}`] = [["default", entry.name.replace(/\.vue$/, "")]];
      }
    }
  };
  for (const name of dirNames) {
    visit(join(srcDir, name), name);
  }
  return {
    components,
    globsExclude,
    dirs: dirNames.map(name => `src/${name}`),
    absDirs: dirNames.map(name => join(srcDir, name)),
  };
}

export function listVueFiles(absDirs: string[]): Set<string> {
  const found = new Set<string>();
  for (const dir of absDirs) {
    for (const file of walkFiles(dir, { match: (_p, name) => name.endsWith(".vue") })) {
      found.add(file);
    }
  }
  return found;
}
