---
name: 架构门禁（libci-arch-guard）
description: libci-arch-guard 设计入口：构建期架构门禁的职责与规则族；语义在 architecture 与 spec-libci-arch 指南。
---

# Arch Guard（libci-arch-guard）

## 定位

`libci-arch-guard` 是构建期架构门禁，将指南约束固化为规则，单向依赖全部被检模块。

## 职责

- **模块拓扑** — 模块登记与依赖 DAG，含集成模块不得直连 workflow 契约/客户端
- **分层方向** — 跨层反向依赖、Repo 与 Assembler 双向边界、工作流生命周期白名单
- **聚合边界** — Repo/DAO 归属、Service→DAO/Biz 单向依赖、Biz 事务禁令
- **持久化** — 事务形态、jOOQ DSL 与 JdbcTemplate 禁用、API 直连 DAO 禁用
- **API 契约** — 路径、注解、响应包装、基础接口约束、持久化对象禁用、非 JSON 通道隔离
- **权限认证** — 端点准入、治理响应模型、机器码隔离、权限域与解析器门控
- **配置** — 直注值禁用、属性对象校验与装箱约束、条件开关、契约模块零 Bean
- **编码约定** — 日志、Lombok、javax/Jackson/空安全注解来源、静态字段、时间 API
- **放置命名** — 端点 / Repo / 引用装配三件套的包归位

规则须链接到指南，并防止目标消失后静默通过；共享判据集中在规则支撑层，测试入口统一。

## 设计去向

| 关注点                                 | 去向                                                   |
|----------------------------------------|--------------------------------------------------------|
| 分层与依赖边界                         | [architecture](../../../.agent/guides/architecture.md) |
| 模块拆分与依赖方向（门禁固化的权威表） | [spec-libci-arch](../../../.agent/libci-spec/arch.md)  |

## 范围边界

不定义约束语义，增删规则须先改指南；门禁失败时修正被检代码，不放宽规则。
