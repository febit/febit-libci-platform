---
name: 框架：数据源（Data Source）
description: 数据源三层结构、拦截层职责与缓存实时同步。
---

# 框架：数据源（Data Source）

> 数据源是「领域数据如何从接口进状态层、再到视图」的骨架。它的职责是 **屏蔽传输细节**，让上层只面对异步流与状态层动作。

## 三层结构

```text
接口层（`defineApi` 声明 url、方法与返回类型，屏蔽 HTTP 客户端）
  → 取数/状态封装（`useFetch` / `useOffsetTableSource` / `useCursorTableSource` / `useMutation`：管 loading、error、retry、分页）
    → 视图（消费取数封装，不直接处理 HTTP 细节）
```

- 视图可以调用接口层声明的端点，但 **取数状态、重试与分页统一走取数封装**；直接 `fetch`/裸 `axios` 调用不在范式内。
- 取数结果以判别联合形态的状态呈现（`FetchState`，契约见 [ts-foundation](../ts-foundation.md)），视图只消费 loading /
  error / retry 语义。

## 拦截层只做两件通用事

- **未登录**：清登录态并跳转，不弹提示——未登录不是「错误」，是状态迁移。
- **限流 / 服务端错误**：统一退避重试，不计入业务错误。
- 业务错误 **不在此拦截**：携带业务码的失败是产品语义，交由呈现层按严重度裁决（见 [feedback](../../../../../.agent/skills/frontend/naiveui/references/feedback.md)）。

## 缓存与实时同步

- **写后失效**：实体变更走写后失效，乐观更新免回查。
- **就地更新**：状态推送命中缓存项就地更新，不重拉列表。整表刷新会丢掉滚动位置与行内展开态，也会把偶发抖动放大成整屏重绘。
- **实时只服务运行态**：订阅登记、引用计数归属与断线取舍见 [realtime](realtime.md)；本层只管「事件来了往哪个缓存项落」。

## 边界

- 数据源不决定「页面 URL 长什么样」——那是 [layout](layout.md) 的路由约定。
- 实时通道自身的连接、重放与断线语义见 [realtime](realtime.md)；日志走独立通道，其连接状态机见 [job-trace](../../../domains/03-execution/job-trace.md)。
- 枚举字典属静态配置，启动时一次性装载，不走异步流按需拉取——它不随业务数据变化。
