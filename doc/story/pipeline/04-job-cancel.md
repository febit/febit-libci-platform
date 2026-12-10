---
name: 作业取消
description: 等待中、运行中与终态作业取消及依赖级联的执行契约。
---

# User Story: 作业取消

## Story

**作为** CI/CD 系统用户 **我希望** 取消正在执行或等待执行的作业 **以便** 快速终止不必要的执行，节省资源

## 场景 1：取消等待中的作业

### 触发条件

- Job `CREATED`、`SCHEDULED` 或 `MANUAL`

### 业务流程

1. 按作业状态分支处理：

- `CREATED` / `SCHEDULED` / `MANUAL` / `PENDING` / `PREPARING` / `DELAYED` → 置为 `CANCELED`
- `RUNNING` → 置为 `CANCELING`，通知 Runner 中止；由 Runner 上报完成转 `CANCELED`

2. 单作业取消按阶段结果传播：`on_success` 下游不启动并置 `SKIPPED`，`always` / `on_failure` 下游仍按条件执行
3. 终态持久化到 DB
4. 触发 Stage 推进

### 验收标准

- [ ] 等待中 Job 取消成功
- [ ] `on_success` 下游不启动并置 `SKIPPED`

## 场景 2：取消运行中的作业

### 业务流程

1. `RUNNING → CANCELING`，通知 Runner 中止
2. 若 Runner 已崩溃：作业已离开 `RUNNING`，不会被心跳失联误判为 `FAILED`；取消收尾最终将其置为 `CANCELED`

### 验收标准

- [ ] `RUNNING` Job 取消成功（最终 `CANCELED`）
- [ ] Runner 崩溃后取消不阻塞，最终仍 `CANCELED`

## 场景 3：取消已终态的作业

### 验收标准

- [ ] 已终态作业拒绝取消

## 场景 4：依赖级联

### 业务规则

- 单作业取消按阶段结果传播：阻断 `on_success` 下游，`always` / `on_failure` 下游仍按条件执行。
- 遇到终态 Job 不再改变其结果。
- `failureAllowed=true` 的 Job 不阻断其下游。

### 验收标准

- [ ] A 被取消 → A 的 `on_success` 下游 B、C 标记 `SKIPPED`，其下游也不启动
- [ ] B 为 `always` / `on_failure` 下游 → 仍按条件启动
- [ ] B 的 `failureAllowed=true` → 其下游不被阻断
