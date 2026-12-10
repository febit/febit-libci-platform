---
name: 账号 Story
description: 账号 Story 索引：功能点到行为契约文件的导航。
---

# 账号 Story

## 定位

按用户可见的功能点组织账号域的行为契约。机制与设计见 [design](../../design/README.md)，未定案需求见 [evolution](../../evolution/README.md)。

| #  | 功能点         | Story                                                 | 用途                                    |
|----|----------------|-------------------------------------------------------|-----------------------------------------|
| 00 | 账号可用性     | [00-availability](00-availability.md)                 | 账号三态、登录与令牌续期                |
| 01 | 凭据安全       | [01-credentials](01-credentials.md)                   | 改密、两步验证自助与管理员重置          |
| 02 | 治理与活跃度   | [02-governance](02-governance.md)                     | 创建、资料维护、筛选与删除              |
| 03 | 个人资料       | [03-profile](03-profile.md)                           | 显示名与头像的自助入口                  |
| 04 | 平台权限       | [04-platform-permission](04-platform-permission.md)   | 权限码授予、替换与撤销                  |
| 05 | 头像           | [05-avatar](05-avatar.md)                             | 账号 / 项目 / 空间头像的上传裁剪能力    |
| 06 | 签发凭据登记簿 | [06-issued-credentials](06-issued-credentials.md)     | 长期凭据台账查询、吊销与 BOT 令牌签发   |
| 07 | 平台观测       | [07-platform-observation](07-platform-observation.md) | 系统审计、系统信息与资源总览            |
| 08 | 跨租户组织治理 | [08-admin-governance](08-admin-governance.md)         | 运维区跨租户项目检索、归档与空间树治理  |
| 09 | 资源生命周期   | [09-resource-lifecycle](09-resource-lifecycle.md)     | 资源停用 / 归档 / 软删 / 只读的统一契约 |
