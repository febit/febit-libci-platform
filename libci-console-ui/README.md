# libci-console-ui

The Vue 3 SPA of the LibCI console. A pnpm project, not a Gradle module. Design:
[`doc/design/modules/console-ui.md`](../doc/design/modules/console-ui.md). Red lines:
[spec-libci-ui](../.agent/libci-spec/ui.md) and [coding-vue-ts](../.agent/guides/coding-vue-ts.md).

## Stack

- **Language** — TypeScript (strict), Vue 3 `<script setup>`.
- **Build** — Vite, auto-import, on-demand Naive UI components and icons.
- **App** — Vue Router, Pinia (persisted), Naive UI, axios, @vueuse/core, @vue-flow + dagre,
  highlight.js.
- **Gates** — vue-tsc, Vitest (jsdom + Browser Mode), Playwright, oxlint, oxfmt, stylelint.

## Run locally

Node and pnpm versions come from `package.json` (`engines`, `packageManager`).

```bash
pnpm install   # deps + pre-commit hook
pnpm dev       # Vite on 5173; /api proxied to the local backend (target in vite.config.ts)
```

## Where code lives

```text
src/           application source
  api/           HTTP client and per-domain APIs (envelope unwrapping, AppError normalization)
  components/    shared business components
  composables/   business composables
  config/        env.ts: build-time switches, environment entry
  directives/    v-can permission gating
  domain/        models, enum dictionaries, permission codes
  i18n/          business messages (zh-CN / en-US), registered into shared/i18n
  layouts/       Login / Index / ProjectHome / AdminArea shells
  router/        routes and guards
  shared/        cross-domain infrastructure: http, rpc, table, trace, contract, auth, oauth, form
                 (useFormModel / LcFormDrawer), composables (useMutation / useFetch), components, i18n
  stores/        Pinia stores
  styles/        global styles and design tokens
  validation/    form validation rules
  views/         pages (auth / home / oauth / project / admin)
  devkit/        development-only self-checks
  test/ test-utils/  test setup and shared helpers

build/         Vite mechanics for vite.config.ts: component scan, auto-reload, chunk groups, analyzer
scripts/       gates: verify.sh, check/ (i18n, license header), gen/ (error metadata)
public/        static assets
e2e/           Playwright specs; backend mocked per spec
```

`vite.config.ts` holds proxy and plugin config; `build/` holds the helpers (typechecked via
`tsconfig.node.json`). `src/shared/generated/` is produced by `pnpm gen:error-meta`.

## Commands

```bash
pnpm typecheck       # vue-tsc + tsconfig.node.json
pnpm lint            # oxlint (lint:fix rewrites)
pnpm fmt             # oxfmt (fmt:check verifies; lint:style / lint:style:fix for CSS and <style>)
pnpm test            # Vitest in jsdom (test:watch to watch)
pnpm test:browser    # Vitest Browser Mode, real Chromium
pnpm test:e2e        # Playwright, local only
pnpm verify          # every gate phase plus build, fails fast
pnpm build           # production bundle; build:test / build:analyze select other modes
pnpm i18n:audit      # message keys (i18n:fix rewrites)
pnpm license:check   # license headers (license:fix rewrites)
pnpm gen:error-meta  # backend error metadata into src/shared/generated
pnpm quickstart:shot # capture screenshots from quickstart on localhost:8060
pnpm deps:check      # dependency drift (deps:upgrade to bump, deps:audit for a production audit)
```

`pnpm verify` chains typecheck → lint → fmt:check → license:check → lint:style → i18n:audit →
test → build, stopping at the first failure. Phase names and order come from `package.json` and
`scripts/verify.sh`; `./scripts/verify.sh <phase>` runs one phase alone. Logs land in
`/tmp/libci-ui-verify.log`.

## Tests and gates

- **jsdom** — logic and components (`pnpm test`).
- **Browser** — layout geometry (table collapse, sticky, teleported styles) in `*.browser.test.ts`
  (`pnpm test:browser`, Chromium).
- **E2E** — user-visible behavior on a real dev server, backend mocked with `page.route`
  (`pnpm test:e2e`).

Both browser tiers need `pnpm exec playwright install chromium` once. CI runs the `verify` phases;
jobs are in [`.libci/rules/`](../.libci/rules/check.yml). The pre-commit hook runs oxlint `--fix`,
oxfmt, the license header and stylelint on staged files.

## Configuration

Env files follow the build mode (`build:test` → `.env.test`). Env switches:
`VITE_APP_ENV`, `VITE_DEVKIT`, `VITE_API_BASE`. `src/config/env.ts` resolves them; components do
not read `import.meta.env` directly. See [vue build](../.agent/skills/frontend/vue/references/build.md).

## Development aids

- **Quick sign-in** (development mode only) — token becomes `Fake <username>` with platform admin
  rights.
- **Devkit panel** (permission catalog, request stats, code tree) — enabled by `VITE_DEVKIT`, or
  by `?devkit` in development and test. Production builds ignore the query override.
- **Screenshots** — `pnpm quickstart:shot` re-captures the seeded quickstart console into
  `quickstart/screenshots/`; the gallery is linked from the [root README](../README.md#screenshots). Pass
  `--base-url`, `--out`, `--user` or `--password` to target another instance.
