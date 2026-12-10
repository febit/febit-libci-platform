---
name: 端点声明
description: 声明后端端点或同步 schema 契约时读。覆盖 `defineApi` 工厂、类型四槽、编译期守卫、路径展开与 schema 维护；不含端点消费与传输层行为。
---

# 端点声明

## WHAT

声明入口是 `defineApi`，出处 `src/shared/http/dsl`，配 `GET` / `LIST` / `SEARCH` / `POST` / `PUT` / `PATCH` / `DELETE` 工厂。
契约写在类型里：`returns`、`body`、`path`、`query` 四槽由 `typeOf<T>()` 承载，零运行期开销，只把类型带进泛型推导。
守卫是纯类型层：槽位漏写或写错在 `vue-tsc` 阶段报错，不必等联调。

## WHEN

适合：

- 新增或修改后端端点声明
- 后端 VO、Form、Filter 变更后同步 schema
- 判某个端点的返回形态是 `Source` 还是 `Promise`

不适合：

- 消费端点、取数、写操作 → [data](data.md)
- 后端端点形态与分页契约 → [spring/web-api](../../../java/spring/references/web-api.md)
- 前端分层红线 → [spec-libci-ui](../../../../libci-spec/ui.md)

## HOW

1. 定位文件：端点进 `src/api/<domain>.ts`，与后端 Controller 一对一
2. 声明类型：`returns` 必写，写操作补 `body`，路径占位符补 `path`
3. 选工厂：查询类用 `GET` / `LIST` / `SEARCH`，写操作按 HTTP 方法选
4. 对齐 schema：`src/api/schema/<domain>.ts` 与后端同名同字段，字段默认可选，后端保证存在、前端确实依赖的字段可标必填
5. 出口：新模块在 `src/api/index.ts` 补一行
6. 跑类型门禁：`./scripts/verify.sh typecheck`，守卫在此阶段报错

### 示例

```ts
export const ProjectCiVariablesApi = defineApi({
  search: SEARCH({
    url: "/projects/{projectId}/ci-variables/search",
    returns: typeOf<Page<CiVariableBrief>>(),
    path: typeOf<{ projectId: number }>(),
    body: typeOf<CiVariableFilter>(),
  }),
  remove: DELETE({
    url: "/projects/{projectId}/ci-variables/{key}/{namespace}",
    returns: typeOf<void>(),
    path: typeOf<{ projectId: number; key: string; namespace: string }>(),
  }),
});
```

## 参考

### 文件布局

| 位置                         | 内容                                 |
|:-----------------------------|:-------------------------------------|
| `src/api/<domain>.ts`        | 端点声明，按后端 Controller 一对一组 |
| `src/api/schema/<domain>.ts` | 类型契约，与后端 `model/` 同名字段   |
| `src/api/index.ts`           | 统一出口                             |

一个文件内可按权限域拆多个 api 对象，同一后端 Controller 常同时服务项目区与超管区。

### 工厂与返回形态

| 工厂                     | HTTP   | 返回         | 调用入参                             |
|:-------------------------|:-------|:-------------|:-------------------------------------|
| `GET`                    | GET    | `Source<R>`  | path 与 query 全空时无参，有则传对象 |
| `LIST`                   | POST   | `Source<R>`  | `{ body? }`                          |
| `SEARCH`                 | POST   | `Source<R>`  | `{ page?, body? }`                   |
| `POST` / `PUT` / `PATCH` | 同名   | `Promise<R>` | `{ ...path, ...query, body }`        |
| `DELETE`                 | DELETE | `Promise<R>` | path 与 query                        |

写操作返回 `Promise`，配 `useMutation`；查询类 `Source<T>` 的消费见 [data](data.md)。`SEARCH` 对应后端 `@PostMapping("/search")` 加 `Pagination` 加 `@RequestBody Filter`。

### 类型槽

| 槽                       | 作用                               |
|:-------------------------|:-----------------------------------|
| `returns: typeOf<T>()`   | 响应载荷类型，兼作 decode 钩子入口 |
| `body: typeOf<T>()`      | 请求体类型                         |
| `path: typeOf<{...}>()`  | 路径占位符类型                     |
| `query: typeOf<{...}>()` | 显式 query 类型，通常省略          |

### 编译期守卫

| 守卫          | 拦什么                                    | 报错标识                    |
|:--------------|:------------------------------------------|:----------------------------|
| `PathOk`      | url 占位符未被 `path` 类型覆盖            | `__error_missing_path`      |
| `BodyOk`      | `GET` 或 `DELETE` 写了 `body`             | `__error_unexpected_body`   |
| `TransformOk` | `transform` 的键不在 path 或 query 类型里 | `__error_bad_transform_key` |

### 路径与参数展开

`expandUrl` 在 `src/shared/http/url.ts`：

- 占位符按名替换为 `encodeURIComponent(value)`
- `{*x}` 与 `{x}` 前端等价，`{*}` 写法用于对齐 Spring 的路径捕获语法
- 未出现在 url 模板里的参数降级为 query 参数
- 值为 `undefined` 的键直接丢弃，不会发出 `x=undefined`
- `transform` 可对单参数做发送前转换

### schema 契约

`schema` 与后端 `*VO` / `*Form` / `*Filter` 同名同字段，字段默认可选、稳定字段可标必填，前端不做非空假设。schema 手工维护，`doc/openapi/` 下按服务拆分的 spec 是生成物，只供对照。改后端 VO 后须同步，否则前端读到 `undefined` 且无编译报错。

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 手写 `http.get(...)` | 职责错位：绕过类型推导与四槽守卫 | `defineApi` 加工厂 | `grep -rn "http.get(" src` |
| `GET` 写了 `body` | 类型不匹配：类型层直接拒绝 | 改用 `SEARCH` 或 `LIST` | `./scripts/verify.sh typecheck` 报 `__error_unexpected_body` |
| url 有 `{id}` 但 `path` 漏声明 | 类型不匹配：运行期拼出字面量 `{id}` | `path: typeOf<{ id: number }>()` | `./scripts/verify.sh typecheck` 报 `__error_missing_path` |
| 后端加字段但 schema 未同步 | 静默失效：读到 `undefined`，无编译报错 | 同步 `src/api/schema/<domain>.ts` | 对照后端 VO 字段清单 |
| 写操作包成 `Source` | 语义反选：`useMutation` 的 loading 语义失效 | 写操作返回 `Promise` | 看是否对写接口 `.present(...)` |
| 领域类型各页重复定义 | 职责错位：同名接口漂移 | 只从 `@/api/schema` 导入 | `grep -rn "^export interface.*VO" src/views` |
