---
name: 架构升迁
description: 提案索引：未定案诉求的痛点、收益与迁移步骤状态。
---

# 架构升迁

## 定位

未定案提案的索引：读者带「该怎么迁移、为何这么选」进来。提案到实施为止，定案后结论回写设计，本文只留推敲过程。

| 标题                             | 文档                                                            |  状态  | 摘要                                                                            |
|:---------------------------------|:----------------------------------------------------------------|:------:|:--------------------------------------------------------------------------------|
| Optional 手动作业不阻塞终态      | [optional-manual-job](optional-manual-job.md)                   | draft  | MANUAL 未区分 optional / blocking，非关键人工步骤拖住流水线与 MR                |
| 动态导出的对外取证与标准字段映射 | [activity-export](activity-export.md)                           | draft  | 审计面只有分页读接口，缺流式导出与 OCSF / ECS 字段落点                          |
| 敏感操作 step-up 二次校验        | [account-lifecycle](account-lifecycle.md)                       | draft  | 敏感操作（重置密码 / 授予权限 / 删除项目）插入 step-up 二次校验；恢复码移出本期 |
| 凭据与项目生命周期收尾           | [credential-lifecycle-rollout](credential-lifecycle-rollout.md) | draft  | 台账与项目/仓库收尾功能的落地分级、迁移步骤与回滚                               |

## 约定

- 提案聚焦 **痛点 → 收益 → 迁移步骤 → 代价**。
