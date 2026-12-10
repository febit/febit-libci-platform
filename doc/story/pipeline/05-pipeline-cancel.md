---
name: 流水线取消
description: 流水线取消、Runner 不可达、终态取消及与重试并发的执行契约。
---

# User Story: 流水线取消

> 本篇只覆盖运行状态可读的取消；运行状态已不存在时的取消见 [07-orphan-cancel](07-orphan-cancel.md)。

## Story

**作为** CI/CD 系统用户 **我希望** 取消正在执行的流水线 **以便** 快速终止不必要的执行，节省资源

## 场景 1：取消运行中的流水线

### 触发条件

- 流水线 `RUNNING`

### 业务流程

1. Execution `RUNNING → CANCELING`（含当前 Stage `CANCELING`）
2. 推进当前 Stage：取消所有可取消 Job
3. 全部 Job 终态后 Stage 落定 `CANCELED`，流水线落定 `CANCELED`
4. 流水线终态 `CANCELED`

### 验收标准

- [ ] 所有非终态 Job 变为 `CANCELED`
- [ ] 所有终态对使用者可见

## 场景 2：Runner 不可达

### 业务流程

1. `RUNNING` Job 置为 `CANCELING`（最终落 `CANCELED`）
2. 尝试通知 Runner；不可达时作业仍收敛到终态
3. 取消流程不阻塞

### 验收标准

- [ ] Runner 崩溃时取消不阻塞
- [ ] 对账最终将 Job 标记为 `CANCELED`

## 场景 3：取消已终态的流水线

### 验收标准

- [ ] 已终态流水线拒绝取消

## 场景 4：取消与重试的并发

### 业务流程

1. `RUNNING → CANCELING` 成功
2. 另一方失败（状态已被修改）→ 被拒绝

### 验收标准

- [ ] 仅一个操作成功，另一方被拒绝

## 业务规则

- 批量取消整体生效，不出现部分作业取消成功。
- 仅通知 `RUNNING` Job 的 Runner，其他状态直接取消。
- 重复取消幂等返回成功。
- 取消流程不阻塞。
