---
name: 构建环境与配置
description: 构建失败、环境差异或发布前核对时读。覆盖三套环境矩阵、构建命令、配置收口点与 Devkit 门控；不含本地起服务与测试分层。
---

# 构建环境与配置

## WHAT

入口 `.env.development` / `.env.test` / `.env.production` 与 `src/config/env.ts`。可调变量：`VITE_APP_ENV`、`VITE_DEVKIT`、`VITE_API_BASE`。
判据是构建产物的行为差异：`VITE_APP_ENV` 决定 `appEnv` 与 `isDev`，Devkit 另由 `VITE_DEVKIT` 与构建 mode 共同决定，逐项对照见环境矩阵。
环境差异单点收口在 `src/config/env.ts`，组件里不读 `import.meta.env`。

## WHEN

适合：

- 构建失败或产物行为与本地不一致
- 新增环境相关开关，需要判该放哪
- 发布前核对环境矩阵

不适合：

- 本地起服务与代理 → `vite.config.ts` 与 `build/`
- 测试分档与命令 → [testing/frontend](../../../testing/references/frontend.md)
- 后端 profile → 后端部署配置

## HOW

1. 判环境：`appEnv`、`isDev`、`devkitEnabled`，不在组件里读 `import.meta.env`
2. 加开关：先在 `.env.*` 三处补齐，再在 `src/config/env.ts` 导出常量
3. 构建：`pnpm build` 走 production，`pnpm build:test` 走 test
4. 排查：先看 `/tmp/libci-ui-verify.log`，失败阶段会 tail 关键行
5. 对比环境差异：对照文末矩阵，而非猜配置

### 示例

配置收口：

```ts
export const appEnv: AppEnv = resolveAppEnv(import.meta.env.VITE_APP_ENV);
export const isDev = appEnv === "development";
export function resolveDevkitEnabled(mode: string, viteDevkit: string | undefined, queryOverride: boolean): boolean {
  if (viteDevkit === "true") {
    return true;
  }
  return (mode === "development" || mode === "test") && queryOverride;
}
export const apiBase: string = import.meta.env.VITE_API_BASE || "/api/v1";
```

## 参考

### 环境矩阵

| 维度            | dev                  | test                  | prod         |
|:----------------|:---------------------|:----------------------|:-------------|
| `VITE_APP_ENV`  | `development`        | `test`                | `production` |
| `VITE_DEVKIT`   | `true`               | `false`               | `false`      |
| `VITE_API_BASE` | `/api/v1`，vite 代理 | `/api/v1`             | `/api/v1`    |
| Devkit 浮动工具 | 开                   | 关，可加 `?devkit` 开 | 关，不可覆盖 |
| 登录页快速登录  | 开                   | 关                    | 关           |

### 命令

包管理器是 pnpm，版本由 `packageManager` 锁定；构建脚本与模式映射以 `package.json` 的 `scripts` 为唯一权威，构建前的类型门禁是 `./scripts/verify.sh typecheck`，不在文档里另抄命令表。

### 收口点

`src/config/env.ts` 暴露 `appEnv` / `isDev` / `devkitEnabled` / `apiBase` / `resolveDevkitEnabled` / `validateEnv`，后者在启动时校验并告警。

### Devkit 门控

`devkitEnabled` 为 `VITE_DEVKIT` 等于 `true`，或 mode 为 development/test 且 URL query 出现 `devkit`。生产构建不接受 query 覆盖，prod 应急调试口已按设计关闭。

### 环境变量缺省

`VITE_APP_ENV` 非法或缺省时回落：dev server 为 `development`，构建产物为 `production`，并给警告。`VITE_API_BASE` 缺省为 `/api/v1`。

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 组件里判断 `import.meta.env.DEV` | 职责错位：差异散落各处，测试与线上不可推演 | 用 `src/config/env.ts` 的常量 | `grep -rn "import.meta.env" src --include=*.vue` |
| 新增变量只改 `.env.development` | 静默失效：test 与 prod 取到 `undefined` | 三处补齐 | 对比三套 env 文件键集 |
| 用 `pnpm build` 产出 test 环境包 | 语义反选：`VITE_APP_ENV` 为 production，Devkit 与快速登录都不对 | `pnpm build:test` | 看产物里的 `VITE_APP_ENV` |
| 命令后接 `\| head` | 静默失效：管道提前关闭，verify 被中断但看不出失败 | 不接管道，看日志文件 | 退出码是否为 0 |
