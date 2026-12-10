---
name: 组织与代码 Story
description: 组织与代码域 Story 索引：空间、项目、成员、配置、变量、仓库与代码源、关注、集成与项目动态的行为契约导航。
---

# 组织与代码 Story

## 定位

本域覆盖空间 / 项目 / 仓库的治理与配置，以及项目内事件流的查看；流水线运行态见 [pipeline](../pipeline/README.md)。机制与设计见 [design](../../design/README.md)。

| #  | 功能点           | Story                                         | 对齐子域                                           |
|----|------------------|-----------------------------------------------|----------------------------------------------------|
| 00 | 项目空间管理     | [00-project-space](00-project-space.md)       | 组织拓扑：项目空间                                 |
| 01 | 项目管理         | [01-project](01-project.md)                   | 组织拓扑：项目、多仓库                             |
| 02 | 空间成员与角色   | [02-space-members](02-space-members.md)       | 组织拓扑：项目空间成员、角色梯度                   |
| 03 | 仓库 CI 配置     | [03-ci-config](03-ci-config.md)               | CI 配置                                            |
| 04 | CI 变量          | [04-ci-variables](04-ci-variables.md)         | CI 变量：三级归属、`protected` / `masked`          |
| 05 | 关注与置顶       | [05-star](05-star.md)                         | 个人偏好：项目 / 仓库关注 + 置顶有序数组可重排     |
| 06 | 仓库 Webhook     | [06-webhooks](06-webhooks.md)                 | 外部事件订阅、验签与映射到流水线源                 |
| 07 | 仓库纳管与代码源 | [07-repository](07-repository.md)             | 仓库纳管、快捷关联（Gitea / GitLab）与代码状态查看 |
| 08 | 项目动态         | [08-activity](08-activity.md)                 | 项目内事件流查看、筛选与每日统计                   |
| 09 | CI 变量命名空间  | [09-ci-var-namespace](09-ci-var-namespace.md) | 命名空间登记、属性维护与删除                       |
| 10 | Git 实例治理     | [10-git-instance](10-git-instance.md)         | 运维区实例注册、启停与引用保护                     |

## 边界

- Runner 的注册与管理属 [runner](../runner/README.md)；流水线的触发、查看与干预属 [pipeline](../pipeline/README.md)。
- 账号、平台权限与头像属 [account](../account/README.md)；头像是主体标识，不因挂载到项目而改域。
