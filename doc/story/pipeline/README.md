---
name: 流水线 Story
description: 流水线域 Story 索引：用户可观测的触发、查看、干预、容错与状态查询行为契约导航。
---

# 流水线 Story

## 定位

本域只收 `(仓库, ref)` 维度上触发、查看、干预与查询流水线执行的 **用户或外部调用方可观测** 行为；
状态机、守护与清理时序等内部机制归 [design/workflow](../../design/mechanisms/workflow/README.md)，清理失败后的人工对账操作归本域。

| #  | 功能点                   | Story                                                   | 对齐设计                       |
|----|--------------------------|---------------------------------------------------------|--------------------------------|
| 00 | 流水线触发               | [00-trigger](00-trigger.md)                             | 触发与计划编译、状态机         |
| 01 | 流水线查看与诊断         | [01-pipeline-view](01-pipeline-view.md)                 | 流水线与作业面（Console 侧）   |
| 02 | 实时查看 Job 日志        | [02-job-trace](02-job-trace.md)                         | 流水线与作业面（Console 侧）   |
| 03 | 作业与流水线重试         | [03-retry](03-retry.md)                                 | 手动重试                       |
| 04 | 作业取消                 | [04-job-cancel](04-job-cancel.md)                       | 状态机、守护                   |
| 05 | 流水线取消               | [05-pipeline-cancel](05-pipeline-cancel.md)             | 状态机                         |
| 06 | 执行超时处理             | [06-timeout](06-timeout.md)                             | 守护与纠错                     |
| 07 | 取消仅存数据库的流水线   | [07-orphan-cancel](07-orphan-cancel.md)                 | 守护与纠错                     |
| 08 | 流水线执行状态查询（读） | [08-execution-status-api](08-execution-status-api.md)   | 运行时存储、北向查询接口       |
| 09 | Holdout 异常账           | [09-holdout](09-holdout.md)                             | 清理失败滞留记录的对账与清除   |
| 10 | 实时观测流水线           | [10-realtime](10-realtime.md)                           | 实时推送与断线兜底             |
| 11 | 流水线手动干预           | [11-pipeline-intervention](11-pipeline-intervention.md) | 触发 / 重试 / 取消的入口与授权 |

## 边界

- 阶段推进、作业调度、受保护上下文的 **执行机制**
  是系统内部行为，真相在 [design/workflow](../../design/mechanisms/workflow/README.md)，不在本域 Story。
- Runner 的拉取、心跳与回报协议属 [runner](../runner/README.md)；CI
  配置与变量的定义属 [organization](../organization/README.md)。
