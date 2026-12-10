---
name: Git 仓库生命周期
description: Git Repo 生命周期决策与对照关系。
---

# Git Repo

## 处置

| Resource                     | Archive                                          | SoftDelete                                       |
|------------------------------|--------------------------------------------------|--------------------------------------------------|
| Git Repo                     | Archive                                          | SoftDelete                                       |
| Issued Credential / Git Repo | Disable                                          | Disable                                          |
| Git Webhook                  | Disable                                          | Disable                                          |
| Runner                       | Deregister                                       | Deregister                                       |
| Pipeline Job                 | 拒绝新触发；在跑不终止                           | 不再派活；已领取不终止                           |
| CI Settings                  | Noop                                             | Noop                                             |
| CI Variable                  | Noop                                             | Noop                                             |
| Git Event Log                | Noop                                             | Noop                                             |
| Project Activity             | 新增 `GIT_REPO_ARCHIVED` + `GIT_WEBHOOK_UPDATED` | 新增 `GIT_REPO_UNLINKED` + `GIT_WEBHOOK_UPDATED` |

## 边界

下表针对 Git Repo 的归档与解绑；「无聚合事务」仅指解绑流程中协作者移除失败后的补偿，项目归档与删除失败整体回滚。

| Resource     | Result                                                                                                                                                                                        |
|--------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Git Repo     | 归档状态独立，不随 Project 归档改写；解归档只翻状态，不回滚已撤销凭据、已禁用订阅与已注销 Runner；Project 删除不软删仓库行                                                                    |
| Runner       | Archive 与 SoftDelete 均注销；注销写入终态并撤销 subject 凭据，旧 token 在校验缓存 TTL 后失效                                                                                                 |
| Pipeline Job | 归档仓库拒绝新触发；已触发（含已领取/运行中）的作业继续跑完、不强制终止；解绑仓库不再派活（含尚未领取的候选），已领取的不终止                                                                 |
| 生命周期步骤 | 归档 revoke→webhook(Disable)→runner(Deregister)→archive；解绑 Git 平台协作者→webhook(Disable)→runner(Deregister)→revoke→soft-delete；协作者移除失败即中止，其余部分完成靠幂等重试，无聚合事务 |
