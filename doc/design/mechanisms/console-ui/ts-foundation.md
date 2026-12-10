---
name: 基础类型契约（TS Foundation）
description: 前端基础类型契约的唯一权威：权限码、状态机、异步流与错误模型。
---

# 基础类型契约（TS Foundation）

> 前端基础类型与契约的 **唯一权威**：权限码、状态机、异步流、错误模型只在此定义一次，其余各处引用而不重声明。本文只讲契约形状与护栏意图。

## 为什么集中定义

- **类型即护栏**：用 branded type 与判别联合，在编译期拦住「把成员码当运维码用」「状态机漏分支」这类运行期不报错、只表现为诡异行为的错。
- **唯一权威**：改类型只改这一处。各处重声明必然漂移，漂移后护栏即失效——这与「基础类型只在这里定义」是同一件事的两面。

## 权限码（branded）

成员码与运维码是 branded
string：值相同、类型不同，表达式层面不可互换。成员上下文只接受成员码、产项目域码；运维上下文只接受运维码、产运维域码（码格式见 [spec-libci-ui 四](../../../../.agent/libci-spec/ui.md)）。

用 `any` 绕开 brand 检查，等于拆掉「用户 ↔ 运维物理隔离」在类型层的护栏（见 [principles](principles.md)）。

## 状态机（判别联合）

- 取数状态（`FetchState<T>` 的 `idle | loading | refreshing | success | empty | error`）是判别联合，以 `kind`
  判别；消费处穷尽分支，漏分支编译报错。
- 作业 / 流水线状态同构——状态是派生值，不是自由字符串；Runner 则用正交标志（`enabled` / `locked` / `deregistered` 加心跳 `online`）表达，不是单一状态。
- 由此，新增状态时所有分支被迫处理。用裸 `if/else` 覆盖即放弃这层保护。

## 异步流（Source）

`Source<T>` 是可链式组合的异步流封装（`map` / `filter` / `tap` / `retry`，实现为 `Promise<T>` 的扩展）； **判别联合的取数状态由
`FetchState` 承载**（同上 `kind` 分支），组件面对流与状态，不碰 HTTP 细节
（骨架见 [data-source](framework/data-source.md)）。

## 错误模型

`AppError`（业务码 + 文案 + 严重度 + 可选的重试性与字段级错误）由传输层把所有异常归一而成。字段级错误与全局错误
**同源、分流呈现**：字段错误落表单字段，全局错误按严重度选渠道（裁决见 [feedback](../../../../.agent/skills/frontend/naiveui/references/feedback.md)）。

## 领域类型

各 VO 的字段类型不在本文重述：以 `libci-console-ui/src/api/schema/` 为准（与后端 VO 同名同字段，写法见
[api-dsl](../../../../.agent/skills/frontend/vue/references/api-dsl.md)）。在此抄录必然与 schema 漂移，漂移的字段类型在运行期为
`undefined`。业务规则见 [domains/](../../domains/) 中对应的一篇。

## 边界

- 本文不规定组件如何消费这些类型——那是 [frontend skill](../../../../.agent/skills/frontend/SKILL.md) 的用法范畴。
- 类型的具体构造手段（如何 brand、如何生成判别联合）可随语言与工具演进，契约形状稳定。
