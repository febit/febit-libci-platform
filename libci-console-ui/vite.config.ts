/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { UserConfig } from "vite";
import { fileURLToPath, URL } from "node:url";
import vue from "@vitejs/plugin-vue";
import AutoImport from "unplugin-auto-import/vite";
import IconsResolver from "unplugin-icons/resolver";
import Icons from "unplugin-icons/vite";
import { NaiveUiResolver } from "unplugin-vue-components/resolvers";
import Components from "unplugin-vue-components/vite";
import { configDefaults, defineConfig } from "vitest/config";
import { analyzePlugins, autoReloadNewComponents, scanComponents } from "./build/index.ts";

const srcDir = fileURLToPath(new URL("./src", import.meta.url));

const { components, globsExclude, dirs, absDirs } = scanComponents(srcDir, ["components", "shared"]);

export const CHUNK_GROUPS = [
  {
    name: "naiveui",
    test: /node_modules[\\/]naive-ui[\\/]/,
    priority: 60,
    includeDependenciesRecursively: false,
  },
  {
    name: "vendor",
    test: /node_modules/,
    priority: 30,
    includeDependenciesRecursively: false,
  },
  {
    name: "",
    test: /.*/,
    priority: 10,
  },
];

export const baseConfig: UserConfig = {
  plugins: [
    vue(),
    autoReloadNewComponents(absDirs),
    AutoImport({
      imports: ["vue", "vue-router", "vue-i18n", "@vueuse/core", components],
      resolvers: [IconsResolver({ prefix: "Icon" }), NaiveUiResolver()],
      dts: "src/auto-imports.d.ts",
    }),
    Components({
      resolvers: [NaiveUiResolver(), IconsResolver({ prefix: "Icon" })],
      dirs,
      globsExclude,
      dts: "src/components.d.ts",
    }),
    Icons({ compiler: "vue3", autoInstall: true }),
  ],
  resolve: {
    alias: { "@": srcDir },
  },
  server: {
    host: true,
    port: 5173,
    proxy: {
      "/api": { target: "http://localhost:8052", changeOrigin: true, ws: true },
    },
  },
  test: {
    environment: "jsdom",
    globals: true,
    exclude: [...configDefaults.exclude, "**/*.browser.test.ts"],
  },
  build: {
    chunkSizeWarningLimit: 2048,
    rolldownOptions: {
      output: {
        codeSplitting: {
          groups: CHUNK_GROUPS,
        },
      },
    },
  },
};

export default defineConfig(({ mode }) => ({
  ...baseConfig,
  plugins: [...(baseConfig.plugins || []), ...analyzePlugins(mode === "analyze")],
}));
