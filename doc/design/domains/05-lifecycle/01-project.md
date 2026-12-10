---
name: 项目生命周期
description: Project 生命周期决策与对照关系。
---

# Project

## 处置

本表列项目归档 / 删除时对各资源的连带处置；各资源自身的操作与责任方见 [00-Resource Lifecycle](00-resource-lifecycle.md)。

| Resource                     | Archive                                         | SoftDelete                                     |
|------------------------------|-------------------------------------------------|------------------------------------------------|
| Project                      | Archive                                         | SoftDelete                                     |
| Project Space                | Noop                                            | Noop                                           |
| Git Repo                     | Noop                                            | Noop                                           |
| Issued Credential / Project  | Disable                                         | Disable                                        |
| Issued Credential / Git Repo | Disable                                         | Disable                                        |
| Git Webhook                  | SoftDelete                                      | SoftDelete                                     |
| Runner                       | Noop                                            | Deregister                                     |
| Project Member               | Noop                                            | Noop                                           |
| Account / BOT                | Disable                                         | Disable                                        |
| Pipeline Job                 | 拒绝新触发；在跑不终止                          | 不强制清退                                     |
| Project Activity / Existing  | Noop                                            | Noop                                           |
| Project Activity / New       | 新增 `PROJECT_ARCHIVED` + `GIT_WEBHOOK_DELETED` | 新增 `PROJECT_DELETED` + `GIT_WEBHOOK_DELETED` |
| System Audit / New           | 新增 `PROJECT_ARCHIVED`                         | 新增 `PROJECT_DELETED`                         |

## 顺序

以下顺序仅用于 SoftDelete；Archive 停入口、封禁身份与凭据撤销后即留存，不注销 Runner。

1. 停止新入口
2. 封禁外部身份与平台 BOT
3. 注销 Project 与 Git Repo 作用域 Runner
4. 留存
5. 完成判据：停止新触发、身份封禁、Runner 注销与项目软删均完成

## 边界

| Resource       | Result                   |
|----------------|--------------------------|
| Git Repo       | 不随 Project 删除        |
| Project Member | 行保留；其它授权不受影响 |
