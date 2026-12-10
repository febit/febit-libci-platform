---
name: ETCD 运行时存储
description: ETCD 运行时存储的键空间结构、并发控制原语与 Lease 语义。
---

# ETCD 运行时存储

> ETCD 作为运行时状态存储，终态经事件异步落库（见 [04-persistence.md](04-persistence.md)
> ）。状态机流转见 [01-state-machine.md](01-state-machine.md)。

## 设计动机

**核心模式**：ETCD 状态机 + 事件驱动持久化——ETCD 编排执行状态机，终态经事件异步落库。

| 问题         | ETCD 方案                                  |
|--------------|--------------------------------------------|
| 延迟高       | 中间态仅存 ETCD，终态才落 DB               |
| 耦合重       | 事件驱动持久化，解耦                       |
| 无法水平扩展 | ETCD CAS 争抢 + Watch 填充本地队列，多实例 |
| 轮询式推进   | Watch 推送 + 事件驱动                      |

## 键空间

运行时状态挂载在单一前缀下，按 `pipeline / stage / job / relation / heartbeat` 分层。键布局由代码定义（唯一权威），本文只约定结构性质：

| 维度             | 荷载类型          | 结构性质                                                                              |
|------------------|-------------------|---------------------------------------------------------------------------------------|
| 执行 (pipeline)  | `PipelineState`   | 每 pipeline 一件                                                                      |
| 阶段 (stage)     | `StageState`      | 由 pipeline + stage iid 定位                                                          |
| 作业 (job)       | `JobState`        | 由 pipeline + stage iid + job iid 定位；retry 覆盖同键                                |
| 依赖 (relation)  | `RelationState`   | 由 pipeline + job + 依赖 job 三元定位                                                 |
| 保活 (heartbeat) | `HeartbeatShared` | Runner 与 Job 两级 Lease；Job 心跳键挂在 job 状态键之下（子键），前缀扫描须按后缀过滤 |

## Value 结构

Value 的类型与字段以代码定义为唯一权威，本文只约定两条性质：

- 状态枚举全集见 [01-state-machine.md](01-state-machine.md)，本文不复述；
- 时间戳由 CAS 方写入，不依赖 ETCD 服务端时间。

## 并发控制 API

| 模式         | 用途                            |
|--------------|---------------------------------|
| CAS 乐观锁   | 所有状态转换                    |
| 原子创建     | Execution/Stage/Job 初始化      |
| 批量原子 CAS | 批量派发、批量取消/跳过         |
| 批量混合写   | Overwrite/IfAbsent/CAS 混合批量 |
| 前缀扫描     | 阶段评估扫描、对账扫描          |
| Watch        | 本地调度队列维护                |

**SidePut**（CAS 事务中原子写入不同前缀的额外 Key）：

| 模式       | 行为                                  |
|------------|---------------------------------------|
| 无条件     | 无条件额外写入                        |
| 仅不存在   | 仅 key 不存在时写入                   |
| 仅版本匹配 | 仅 modRevision 匹配时写入（CAS 守卫） |

## Lease

| Lease            | TTL（默认）       | 续约              | 用途            |
|------------------|:-----------------:|-------------------|-----------------|
| Job Heartbeat    | 30s（默认，可配） | Runner 活动时续约 | 保活 + 超时检测 |
| Runner Heartbeat | 40s（默认，可配） | —                 | Runner 在线检测 |
