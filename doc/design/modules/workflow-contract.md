---
name: 工作流契约（libci-workflow-contract）
description: libci-workflow-contract 设计入口：跨进程契约（CDC 事件/状态/键空间/传输模型）；职责与去向在此登记。
---

# Workflow Contract（libci-workflow-contract）

## 定位

`libci-workflow-contract` 是 workflow 的跨进程共享契约。消费方与工作流应用共版，不随服务拆分变化。

## 职责面

- **CDC 编解码与事件** — 变更数据捕获的 codec 与状态变更、心跳丢失事件
- **状态模型** — 状态机各态与状态快照（Job / Pipeline / Stage / Relation / Cleanup）
- **存储键空间** — etcd 键布局约定
- **跨服务传输模型** — 服务间调用引用的值对象、参数与结果

## 设计去向

| 契约面             | 去向                                                                           |
|--------------------|--------------------------------------------------------------------------------|
| etcd 键布局        | [workflow/02-runtime-storage.md](../mechanisms/workflow/02-runtime-storage.md) |
| 状态记录与状态枚举 | [workflow/01-state-machine.md](../mechanisms/workflow/01-state-machine.md)     |
| CDC 事件           | [workflow/06-events.md](../mechanisms/workflow/06-events.md)                   |
| 状态落库载荷       | [workflow/04-persistence.md](../mechanisms/workflow/04-persistence.md)         |
