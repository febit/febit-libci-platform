---
name: 启动装配（libci-boot）
description: libci-boot 设计入口：auth 与基础设施运行时；职责与去向在此登记。
---

# Boot（libci-boot）

## 定位

`libci-boot` 把 libci-common 的公共定义落实为运行时 Bean，是 auth 与基础设施的装配模块。

## 职责面

- **认证授权** — 令牌编解码、主体解析、权限校验实现、Web 认证装配
- **凭据生命周期** — Runner 令牌签发、签发凭据登记与核验、使用记录
- **可观测** — request-id、活动、审计、应用事件总线
- **数据访问定制** — jOOQ / Jackson 定制、持久化错误映射
- **加密** — 密钥环与加解密服务
- **基础设施装配** — Flyway / 缓存 / Rabbit / HTTP 客户端超时、Bean 命名

## 设计去向

| 关注点                                        | 去向                                                                       |
|-----------------------------------------------|----------------------------------------------------------------------------|
| 身份标识契约（主体身份串、账号命名）          | [common/identity.md](../mechanisms/common/identity.md)                     |
| 签发凭据登记簿（Runner 令牌等长期凭据登记）   | [common/issued-credential.md](../domains/01-identity/issued-credential.md) |
| 全链路错误契约（PersistenceErrors、异常映射） | [common/error-contract.md](../mechanisms/common/error-contract.md)         |
| 用户目录与认证边界                            | [project](../domains/01-identity/project.md)                               |
| 项目成员角色与权限边界                        | [roles](../domains/01-identity/roles.md)                                   |

## 范围边界

- 账号增删改查与登录端点归 `libci-console`。
- 权限矩阵求值模型在 libci-common 的契约层，运行时求值在此。
