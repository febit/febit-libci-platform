/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Plugin, PluginOption } from "vite";
import { visualizer } from "rollup-plugin-visualizer";
import { listVueFiles } from "./scan-components.ts";

const RELOAD_DEBOUNCE_MS = 200;

/** unplugin's component scan indexes at startup and ignores files added at runtime, hence the restart. */
export function autoReloadNewComponents(componentDirs: string[]): Plugin {
  let restartTimer: ReturnType<typeof setTimeout> | undefined;
  return {
    name: "libci:new-components-reload",
    configureServer(server) {
      const known = listVueFiles(componentDirs);
      componentDirs.forEach(dir => server.watcher.add(dir));
      server.watcher.on("add", (file: string) => {
        if (!file.endsWith(".vue") || known.has(file)) {
          return;
        }
        known.add(file);
        clearTimeout(restartTimer);
        restartTimer = setTimeout(() => server.restart(), RELOAD_DEBOUNCE_MS);
      });
      server.httpServer?.once("close", () => clearTimeout(restartTimer));
    },
  };
}

export function analyzePlugins(enabled: boolean): PluginOption[] {
  if (!enabled) {
    return [];
  }
  return [visualizer({ gzipSize: true, brotliSize: true, filename: "stats.html" })];
}
