---
name: 前端测试
description: 写前端测试时读：jsdom、Browser Mode、E2E 的配置、文件命名与命令，组件测试底座，布局几何与拦截前缀的必配必避。
---

# 前端测试

## WHAT

共用一份 Vite 配置。

- jsdom 档：`vite.config.ts` 的 `baseConfig.test` 设 `environment: "jsdom"` 与 `globals: true`，`exclude` 排除 `**/*.browser.test.ts`
- Browser Mode：`vitest.browser.config.ts` 用 `mergeConfig(baseConfig)` 覆盖 `test.*`，`include: ["src/**/*.browser.test.ts"]`，`css: true`，provider 为 playwright 的 headless chromium
- E2E：`playwright.config.ts` 设 `testDir: "./e2e"`、`testMatch: "**/*.e2e.ts"`、`testIdAttribute: "data-test"`，`webServer` 起 vite 于 5199 端口
- 底座 `src/test-utils/*`：`pinia.ts` 的 `setupPinia()`、`i18n.ts` 的 `mockSharedI18n()`、`member-code.ts` 的 `asMemberCode()`，另有 `websocket.ts` 与 `app-error.ts`

## WHEN

- 适合：纯逻辑、契约、组件结构性行为 → jsdom 档
- 适合：布局几何、sticky 与滚动、teleport 后样式是否生效 → Browser Mode
- 适合：跨层装配后的用户可见行为，如路由守卫、登录、外壳渲染 → E2E
- 不适合：组件封装与交互规范 → [naiveui](../../frontend/naiveui/SKILL.md)
- 不适合：样式体系本身 → [spec-libci-ui](../../../libci-spec/ui.md)
- 不适合：被测代码的前端编码红线，如初始化未拉数据、类型正确性 → [coding-vue-ts](../../../guides/coding-vue-ts.md)

## HOW

1. 选档：先问断的是逻辑、几何还是装配后行为，不按习惯选
2. 跑单档：`./node_modules/.bin/vitest run`、`./node_modules/.bin/vitest run --config vitest.browser.config.ts`、`./node_modules/.bin/playwright test`
3. 跑全套：`cd libci-console-ui && ./scripts/verify.sh`，阶段名与 `package.json` 脚本同名，可选阶段用 `./scripts/verify.sh test:browser`
4. 组件测试：`setupPinia()` 起全新 pinia，`vi.hoisted` 持有 mock 实例，`vi.mock` 工厂里异步 `import()` 取 `src/test-utils` 的 helper
5. Browser Mode：自建 flex 宿主，`host.appendChild(wrapper.element)`，断言前 `flushPromises()` 加两帧 `requestAnimationFrame`，并 `import "@/styles/global.css"`
6. E2E：`page.route(/\/api\/v1\//, ...)` 只圈真实 API 前缀，其余请求 `route.continue()`
7. 首次跑浏览器档或 E2E 前装浏览器：`./node_modules/.bin/playwright install chromium`

### 示例

布局几何，来源 `libci-console-ui/src/shared/table/LcTableView.browser.test.ts`：

```ts
function mountInFlexHost(height: number): Hosted {
  const host = document.createElement("div");
  host.style.cssText = `display:flex;flex-direction:column;height:${height}px`;
  document.body.appendChild(host);

  const wrapper = mount(LcTableView<Row, Record<string, unknown>>, {
    props: {
      source: useListTableSource<Row>({ rowKey: "id", fetch: () => fromPromise(Promise.resolve(ROWS)) }),
      columns: COLUMNS,
    },
    global: { plugins: [createPinia(), i18n] },
  });
  host.appendChild(wrapper.element as HTMLElement);
  const hosted = { host, wrapper };
  mounted.push(hosted);
  return hosted;
}

async function settleLayout(): Promise<void> {
  await flushPromises();
  for (let i = 0; i < 2; i++) {
    await new Promise<void>(resolve => requestAnimationFrame(() => resolve()));
  }
}
```

组件 mock，来源 `libci-console-ui/src/views/admin/components/SystemInfoValue.test.ts`：

```ts
const mocks = vi.hoisted(() => ({ copy: vi.fn<(text?: string) => Promise<boolean>>() }));

vi.mock("vue-i18n", () => ({
  useI18n: () => ({ t: (key: string) => `T:${key}` }),
}));

vi.mock("@/shared/composables/useCopyClipboard", () => ({
  useCopyClipboard: () => ({ copy: mocks.copy }),
}));

vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n();
});
```

## 参考

### 档位对照

| 档 | 配置来源 | 文件 | 只写什么 |
|:--|:--|:--|:--|
| jsdom | `vite.config.ts` 的 `test` | `src/**/*.test.ts` | 纯逻辑、契约、组件结构性行为；无排版引擎，尺寸恒 0 |
| Browser Mode | `vitest.browser.config.ts` | `src/**/*.browser.test.ts` | 布局几何、sticky 与滚动、teleport 后样式 |
| E2E | `playwright.config.ts` | `e2e/*.e2e.ts` | 跨层装配后的用户可见行为，后端由用例自备 mock |

`*.browser.test.ts` 已被 jsdom 档的 `exclude` 排除，两边不会互相执行。

### test-utils

| 模块 | 导出 | 用途 |
|:--|:--|:--|
| `pinia.ts` | `setupPinia()` | 每次新建 pinia 并设为 active，避免跨用例串扰 |
| `i18n.ts` | `mockSharedI18n(options)` | 共享 i18n 的 mock 工厂，默认 `t` 返回 `T:<key>`、`te` 恒 true |
| `member-code.ts` | `asMemberCode(code)` | 造 brand type 形式的权限码 |
| `websocket.ts` | `FakeWebSocket`、`openSocket`、`ackRequest`、`ackAll`、`emitEvent`、`sentMessages` | realtime 用例的连接、鉴权、事件与出站帧 |
| `app-error.ts` | `fakeAppError(overrides)`、`asAppError(err)` | 造 `AppError` 或把普通错误对象转成它 |

### realtime 与 WebSocket

realtime store 验的是订阅生命周期与帧顺序，用替身驱动，不连真 socket。

- 安装：`vi.stubGlobal("WebSocket", FakeWebSocket)`，`beforeEach` 清空 `FakeWebSocket.instances`
- 连接：`openSocket()` 触发 `onopen`，`ackRequest(ws, "/v1/auth")` 放行鉴权并 flush 排队订阅
- 订阅：`ackRequest(ws, method)` 按 method 找首条请求并回 `result`，`ackAll` 回全部同 method 请求
- 事件：`emitEvent(ws, method, params)` 下发服务端推送
- 时间：`vi.useFakeTimers()` 控住 ping 与重连退避，`afterEach` 经 `vi.useRealTimers()` 还原
- 出站：`sentMessages(ws)` 断 `method` 与 `params`，不只断条数
- 收尾：`vi.unstubAllGlobals()`，避免替身泄漏到同文件后续用例

代表：`src/stores/realtime.test.ts`；纯协议编解码见 `src/shared/rpc/websocketProtocol.test.ts`。

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| 布局断言写进 `*.test.ts` | 类型不匹配：jsdom 无排版引擎，尺寸恒 0，断言必失败或被改成恒通过 | 改名为 `*.browser.test.ts` | 看断言是否读 `clientHeight` 或 `getBoundingClientRect` |
| `vi.mock` 工厂同步引用 helper | 符号提升类：模块提升导致 TDZ | `vi.hoisted` 或异步工厂加动态 `import()` | 看 `vi.mock` 是否引用顶层 const |
| 只 mock `@/shared/i18n` | 静默失效：组件走 `useI18n()` 另一套实例 | 连 `vue-i18n` 一起 mock，见示例 | 看用例是否 import `vue-i18n` 的 mock |
| 首次跑浏览器档未装 chromium | 符号不存在：`Executable doesn't exist` | `./node_modules/.bin/playwright install chromium` | 报错原文匹配 |
| E2E 用真实后端数据断言项目可见 | 越权：无报错，他人项目也算通过 | `page.route` 固定归属，断 `data-test` 里的归属字段 | 看 E2E 是否有未拦截的 `api/v1/projects` |
| `findComponent({ name })` 找 naive 组件 | 语义反选：自动注册后组件名匹配不到，返回空 wrapper | 用 DOM 选择器，如 `.n-data-table` | 看断言是否返回空 wrapper |
| 直接跑 `vitest` 而非 `vitest run` | 静默失效：进入 watch 不退出，CI 挂起 | `vitest run`，或经 `./scripts/verify.sh` | 看命令是否带 `run` |
| 连真 WebSocket 测 realtime | 职责错位：端口与时序都不稳，CI 偶发超时 | `vi.stubGlobal("WebSocket", FakeWebSocket)` | 看用例是否出现 `ws://` |
| 订阅断言不等 `ack` | 静默失效：`subscribe` 的 Promise 悬挂，用例超时 | `ackRequest(ws, method)` 后再 `await` | 看 `await subscribe` 前是否有 ack |
| 用真实定时器跑重连 | 静默失效：退避不可控，用例耗时受负载影响 | `vi.useFakeTimers()` | 看 realtime 用例是否启用假定时器 |
| 出站断言只比条数 | 语义反选：帧顺序与 method 才是契约 | `sentMessages(ws)` 断 `method` 与 `params` | 看断言是否只断 `length` |
