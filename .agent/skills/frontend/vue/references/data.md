---
name: 取数与写操作
description: 列表取数、写操作或接筛选栏时读。覆盖分页数据源、`useMutation` 与 `useFetch` 的契约及易踩行为；不含表格渲染与端点声明。
---

# 取数与写操作

## WHAT

入口 `src/shared/table/source.ts` 的 `useOffsetTableSource`、`useCursorTableSource`、`useListTableSource`，按后端分页形态选，共用同一份出口契约。
调用方只选源，不自己组装分页器：`createOffsetPager` / `createLcCursorPager` / `createListPager` 由数据源内部装配。
写操作走 `useMutation`，只读取数走 `useFetch`，两者都暴露可判 `kind` 的状态；失败呈现的分派见 [feedback](../../naiveui/references/feedback.md)。

## WHEN

适合：

- 列表页接后端分页、筛选、排序
- 一次写操作，需要 loading 与失败呈现
- 只读单次取数

不适合：

- 声明端点与类型契约 → [api-dsl](api-dsl.md)
- 表格渲染与列定义 → [naiveui](../../naiveui/SKILL.md)
- 项目上下文装配 → [layout-and-routing](layout-and-routing.md)

## HOW

1. 看后端分页形态：`page` 与 `size` 用偏移源，`after` 游标用游标源，一次拉全量用列表源
2. 声明 `filters`，字段即筛选白名单，`wire` 只送声明过的键
3. 写 `fetch`，返回 `Source<TableResult<TRow, N>>`，行与导航载荷都在内
4. 非 `LcTableView` 装载时，`onMounted(() => table.reload())`
5. 写操作走 `useMutation`，别自己管 loading
6. 只读一次用 `useFetch`，错误默认由框架弹
7. 需要行内错误就设 `errorsToCaller: true`，呈现责任随之转给调用方

### 示例

游标分页：

```ts
const holdout = useCursorTableSource<HoldoutPipelineVO>({
  rowKey: "pipelineId",
  initialSize: PAGE_SIZE,
  append: true,
  fetch: ({after, size}) => AdminHoldoutPipelinesApi.page({after: after ?? undefined, size}),
});
```

带筛选，节选自 `src/views/admin/Audit/index.vue`：

```ts
const table = useCursorTableSource<SysAuditVO, AuditFilterState>({
  rowKey: row => `${row.createdAt}-${row.actorRef ?? ""}-${row.type}-${row.objectId ?? ""}`,
  initialSize: 50,
  append: true,
  filters: {
    q: "",
    objectTypes: null,
    dateRange: recentMonthsRange(3),
  },
  fetch: ({after, size, filter}) =>
      SysAuditsApi.search({
        size,
        body: {
          beforeId: after != null ? String(after) : undefined,
          q: filter.q || undefined,
          objectTypes: filter.objectTypes ?? undefined,
          ...filter.dateRange,
        },
      }),
});
```

## 参考

### 分页数据源

| 分页形态 | composable             | 适用                     |
|:---------|:-----------------------|:-------------------------|
| `offset` | `useOffsetTableSource` | 传统 `page` 与 `size`    |
| `cursor` | `useCursorTableSource` | `after` 游标，深分页稳定 |
| `list`   | `useListTableSource`   | 一次性拉全量             |
| 通用     | `useTableSource`       | 需自行组合 pager         |

### 出口契约

| 成员           | 类型                | 说明                                                                        |
|:---------------|:--------------------|:----------------------------------------------------------------------------|
| `rows`         | `Ref`               | 取 `.value`，模板自动解包                                                   |
| `state`        | `FetchState`        | 按 `kind` 判别，枚举见 [components](../../naiveui/references/components.md) |
| `filters`      | `F`                 | 筛选模型，可直接绑控件                                                      |
| `wire`         | 计算属性            | 归一化后的请求载荷                                                          |
| `active`       | `Ref<boolean>`      | 是否有非默认筛选                                                            |
| `setFilter`    | `(patch) => void`   | 只对声明过的字段生效                                                        |
| `clearFilter`  | `() => void`        | 回到初值                                                                    |
| `filterActive` | `(name) => boolean` | 单字段是否有值                                                              |
| `reload`       | `() => void`        | 同步触发，可作 `:action`                                                    |
| `refresh`      | `() => Promise`     | 返回 Promise，可 await                                                      |
| `retry`        | `() => void`        | 返回 void，不作 `:action`                                                   |
| `pager`        | `Pager`             | 分页器实例，`LcTableView` 从中取 `pagination` 与 `footer`                   |

### 筛选栏

`useFilterBar` 管筛选状态机，`LcTableToolbarFilter` 管渲染位，字段定义用 `FilterFieldDef`。`normalizeFilters` 负责把裸值、空值与带 `init`、`toWire` 的字段定义归一。

### 写操作

`useMutation` 的约定：

- 在飞调用按序排队，不复用 Promise，避免把别人的结果报给本次调用
- 失败默认弹，字段错误优先落 `fieldSink`，`errorsToCaller: true` 时只写 `state.error`
- 成功后只失效相关 L2 缓存，其余视图靠 realtime 同步

确认责任归 [feedback](../../naiveui/references/feedback.md)，本文件不复述。

### 只读取数

`useFetch` 的约定：

- `autoRetry` 默认 0，传输错误不自动重试；需要时显式传次数
- `lastData` 是只读 `shallowRef`，保留上一份成功数据

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 网格页首屏空白 | 静默失效：数据源不自触发首屏 | `onMounted(() => table.reload())` | Network 面板看首屏是否发请求 |
| `retry` 传给 `:action` | 语义反选：返回 void，loading 与成功态失效 | 用 `refresh` | 看 `:action` 绑的是哪个成员 |
| `rows` 直接当数组遍历 | 静默失效：拿到的是 Ref，`.length` 恒为 `undefined` | 模板写 `rows`，脚本写 `rows.value` | `./scripts/verify.sh typecheck` |
| 筛选项不进 `filters` 声明 | 静默失效：`wire` 不送该键，后端收不到 | 在 `filters` 里声明初值 | Network 面板看请求载荷 |
| 写操作自己置 loading | 职责错位：与 `useMutation` 的 state 打架，按钮状态闪回 | 只用 `mutation.loading` | `grep -rn "loading.value = " src` 应为 0 |
