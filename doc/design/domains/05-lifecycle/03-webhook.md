---
name: Git Webhook 生命周期
description: Git Webhook 生命周期决策与对照关系。
---

# Git Webhook

## 处置

| Resource                    | Disable                    | SoftDelete                                |
|-----------------------------|----------------------------|-------------------------------------------|
| Git Webhook                 | Disable                    | SoftDelete                                |
| Issued Credential / Webhook | Noop                       | Disable                                   |
| Git Event Log               | Noop                       | Noop                                      |
| Project Activity            | 新增 `GIT_WEBHOOK_UPDATED` | 新增 `GIT_WEBHOOK_DELETED` + 所属项目活动 |

## 边界

| Resource    | Result                                                   |
|-------------|----------------------------------------------------------|
| Consistency | 批量删除与单条删除处置一致                               |
| Archive     | 所属 Project / Git Repo 归档或解绑后不产生新投递与新触发 |
