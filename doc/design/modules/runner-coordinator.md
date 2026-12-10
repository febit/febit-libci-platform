---
name: Runner 协调端（libci-runner-coordinator）
description: GitLab Runner v4 协议协调端（libci-runner-coordinator）的职责索引：注册、作业拉取、日志、产物、调度投影与作业下发通知。
---

# Runner 协调端（libci-runner-coordinator）

## 定位

GitLab Runner v4 协议协调端（对外 `/api/v4/*`）：只承载协议、边界状态与调度投影；作业执行真相见 [workflow](../mechanisms/workflow/README.md)。可视化面见 [Runner 管理 Story](../../story/runner/00-runner-management.md)。

## 职责面

| 关注点       | 职责                                                                             |
|--------------|----------------------------------------------------------------------------------|
| Runner 协议  | 注册、Job 拉取、日志、产物；服从 GitLab Runner v4 协议（路径与 JSON snake_case） |
| 调度投影     | 本地投影存储                                                                     |
| 作业下发通知 | 把 workflow 的调度事件转为候选投影与下发通知                                     |

## 详细设计索引

| 关注点      | 详细设计                                             | 对齐 Story                                                     |
|-------------|------------------------------------------------------|----------------------------------------------------------------|
| Runner 接入 | [job-dispatch](../mechanisms/runner/job-dispatch.md) | [story/01-job-dispatch](../../story/runner/01-job-dispatch.md) |

## 范围边界

- 作业执行状态机、重试 / 守护（见 [workflow](../mechanisms/workflow/README.md)）
- Runner 令牌、项目绑定、标签与并发配置的可视化管理（见 [Runner 管理 Story](../../story/runner/00-runner-management.md)）
- 密钥 / 证书存储细节（仅持有引用）
