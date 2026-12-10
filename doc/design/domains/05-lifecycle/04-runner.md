---
name: Runner 生命周期
description: Runner 生命周期决策与对照关系。
---

# Runner

## 轴

| Axis             | Source             | Persist |
|------------------|--------------------|---------|
| Enabled          | Console            | Yes     |
| Locked           | Console            | Yes     |
| Deregistered At  | Console            | Yes     |
| Heartbeat Online | Runner Coordinator | No      |

## 处置

| Resource | Disable | Deregister |
|----------|---------|------------|
| Runner   | Disable | Deregister |

触发映射：Git Repo / Archive、Project / SoftDelete、Git Repo / SoftDelete（解绑）走 Deregister；Maintenance 走 Disable；自助 unregister 走 Disable。Project / Archive 不写 runner 行，但撤销 PROJECT / GIT_REPO scope 凭据会连带使该范围 Runner token 失效。

## 边界

| Resource        | Result                                           |
|-----------------|--------------------------------------------------|
| Locked          | 作用域约束，与 Enabled 正交                      |
| Deregistered At | 终态；保留记录；不物理删                         |
| Self Unregister | 自助注销只撤销凭据并停心跳，不写 Deregistered At |
