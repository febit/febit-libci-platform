---
name: 执行资源（Runner）Story
description: 执行资源域 Story 索引：Runner 的管理面与 IO 对接行为契约导航。
---

# 执行资源（Runner）Story

## 定位

本域覆盖执行资源的注册绑定，以及兼容 GitLab Runner 的作业拉取与状态回报协议；管理面（人）与协议面（外部调用方）同属一个领域。

| #  | 功能点             | Story                                           | 读者   | 对齐设计                  |
|----|--------------------|-------------------------------------------------|--------|---------------------------|
| 00 | Runner 管理        | [00-runner-management](00-runner-management.md) | 管理员 | 执行资源（Console 侧）    |
| 01 | 作业下发与状态回报 | [01-job-dispatch](01-job-dispatch.md)           | Runner | Runner 接入 IO 边界       |
| 02 | 协议端点与状态码   | [02-protocol](02-protocol.md)                   | Runner | GitLab Runner v4 兼容协议 |
| 03 | 作业载荷字段       | [03-job-payload](03-job-payload.md)             | Runner | 作业定义到载荷的映射      |

## 边界

- 作业状态机的推进、重试、守护是 [design/workflow](../../design/mechanisms/workflow/README.md) 的真相，本域只搬运协议与边界状态。
- 作业的可视化查看与手动干预属 [pipeline](../pipeline/README.md)。
