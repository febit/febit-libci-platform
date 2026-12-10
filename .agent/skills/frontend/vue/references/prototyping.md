---
name: 可执行原型
description: 后端未就绪而要跑出真原型、或要铺开组件各状态时读。覆盖用 `Source` 造数据的做法与五态呈现清单；不含正式端点声明与测试分档。
---

# 可执行原型

## WHAT

边界只有一条：组件只认 `Source<T>`，不认 HTTP。`Source<T>` 是带算子的 Promise，定义在 `src/shared/contract/source.ts`。
造数据的最小手段是 `fromPromise`，把任意 Promise 包成 `Source`。把真 `api` 换成 fixture，五态就能在没有后端时逐个看到。

## WHEN

适合：

- 后端接口未就绪，先把交互与状态跑通
- 设计评审要看到真实组件在同一页里的样子
- 评审要覆盖空态与异常态，后端又造不出这些数据

不适合：

- 正式端点声明与类型契约 → [api-dsl](api-dsl.md)
- 测试分档、`test-utils` 与组件测试坑 → [testing/frontend](../../../testing/references/frontend.md)
- 视觉规范本身 → [spec-libci-ui](../../../../libci-spec/ui.md)

## HOW

1. 造数据：`fromPromise(Promise.resolve(FIXTURES))`
2. 接组件：把 fixture 源传给 `source`，或临时替换该页 `fetch` 分支
3. 造异常：返回 `Promise.reject`，看 `state.kind` 是否落 `error`
4. 造空态：返回空数组，看是否命中 `empty` 而非 `success`
5. 逐态切换：同一处渲染依次过五态，确认每态都有呈现
6. 收尾：原型分支不进主干，正式端点回 [api-dsl](api-dsl.md)

### 示例

把页面某分支短路成空数据：

```ts
return fromPromise(
  Promise.resolve({ rows: [], meta: { total: 0, page: 1, size: page.size } } as Page<CiVariableRow>),
);
```

## 参考

### Source 算子

| 算子         | 作用                                 |
|:-------------|:-------------------------------------|
| `map`        | 变换载荷，也用于把分页响应归成表格行 |
| `filter`     | 按谓词丢弃                           |
| `tap`        | 旁路观察，不改载荷                   |
| `retry`      | 失败重试固定次数                     |
| `retryWhen`  | 按错误谓词决定是否重试               |
| `timeout`    | 超时转错误                           |
| `catchError` | 就地兜底，可返回替换值               |
| `suppress`   | 抑制错误上报                         |
| `present`    | 指定错误呈现落点                     |
| `toStore`    | 成功后写入 store                     |
| `subscribe`  | 命令式订阅                           |

### 五态呈现

| 状态         | 造法                       | 看什么                         |
|:-------------|:---------------------------|:-------------------------------|
| `loading`    | 返回永不 settle 的 Promise | 骨架是否出现，且不闪布局       |
| `empty`      | 返回空数组                 | 是否给行动指引，而非空白       |
| `error`      | `Promise.reject`           | 是否行内可重试，而非只剩通知   |
| `refreshing` | 先成功再返回挂起 Promise   | 旧数据是否保留，顶栏是否有指示 |
| `success`    | 返回 fixture               | 字段渲染与列宽                 |

### 边界

原型验证的是契约与交互，不是视觉像素，视觉走 [theme](theme.md)。原型分支是临时代码，接口就绪即删，不留开关。

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 组件里 `fetch` 直连并判环境返回 fixture | 职责错位：原型代码混入主干，上线忘删 | 只替换 `fetch` 分支，或临时改 `source` | `grep -rn "FIXTURE\|MOCK" src` |
| fixture 绕过 `Source` 直接塞数组 | 类型不匹配：丢掉算子与错误上报 | `fromPromise` 包一层 | `./scripts/verify.sh typecheck` |
| 只造 success 一种 | 语义反选：空态与错误态上线才暴露 | 五态逐个铺 | 对照上表逐项打勾 |
| 原型里写死颜色与间距 | 职责错位：评审结论建立在错样式上 | 用主题令牌 | `./scripts/verify.sh lint:style` |
