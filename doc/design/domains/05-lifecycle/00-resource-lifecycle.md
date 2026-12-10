---
name: 资源生命周期
description: 资源生命周期索引与责任矩阵。
---

# Resource Lifecycle

## 索引

| Doc                                       | Resource                                                                                         |
|-------------------------------------------|--------------------------------------------------------------------------------------------------|
| [01-Project](01-project.md)               | Project Space, Project, Issued Credential / Project, Project Member, Account / BOT, Pipeline Job |
| [02-Repo](02-repo.md)                     | Git Repo / Issued Credential / Git Repo / Git Webhook / Runner                                   |
| [03-Webhook](03-webhook.md)               | Git Webhook / Issued Credential / Git Event Log                                                  |
| [04-Runner](04-runner.md)                 | Runner                                                                                           |
| [05-Log](05-log.md)                       | Project Activity / System Audit / Git Event Log                                                  |
| [Todos](../../../todos.md)                | 下一步动作                                                                                       |
| [Evolution](../../../evolution/README.md) | 未定案取舍                                                                                       |

## 责任

本表列各资源自身可执行的操作与责任方；项目归档 / 删除时对各资源的连带处置见 [01-Project](01-project.md)。Disable 停用但保留记录，SoftDelete 软删记录并保留关联历史；项目归档对 Webhook 走 SoftDelete，仓库归档走 Disable。

| Resource                     | Write    | ReadOnly | Update   | Archive | Disable | SoftDelete | Deregister | Purge    |
|------------------------------|----------|----------|----------|---------|---------|------------|------------|----------|
| Project Space                | Console  | No       | Console  | /       | /       | Console    | /          | /        |
| Project                      | Console  | No       | Console  | Console | /       | Console    | /          | /        |
| Project Member               | Console  | No       | /        | /       | /       | /          | /          | /        |
| Git Repo                     | Console  | No       | Console  | Console | /       | Console    | /          | /        |
| Issued Credential / Project  | Console  | No       | /        | /       | Console | /          | /          | Console  |
| Issued Credential / Git Repo | Console  | No       | /        | /       | Console | /          | /          | Console  |
| Issued Credential / Webhook  | Console  | No       | /        | /       | Console | /          | /          | Console  |
| Git Webhook                  | Console  | No       | Console  | /       | Console | Console    | /          | /        |
| Git Event Log                | Webhook  | Yes      | /        | /       | /       | /          | /          | External |
| Runner                       | Console  | No       | Console  | /       | Console | /          | Console    | /        |
| Pipeline Job                 | Workflow | Yes      | Workflow | /       | /       | /          | /          | Workflow |
| Project Activity             | Console  | Yes      | /        | /       | /       | /          | /          | External |
| System Audit                 | Console  | Yes      | /        | /       | /       | /          | /          | External |
| Account / BOT                | Console  | No       | Clients  | /       | Console | /          | /          | /        |
| CI Settings                  | Console  | No       | Console  | /       | /       | /          | /          | /        |
| CI Variable                  | Console  | No       | Console  | /       | /       | Console    | /          | /        |
