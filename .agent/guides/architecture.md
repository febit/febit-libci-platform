---
name: 架构规范
description: 架构约定：分层职责、依赖方向、配置与基础设施分离。
---

# 架构规范

> 跨 Java 项目通用的稳定原理。后端落法见 [spec-libci-arch.md](../libci-spec/arch.md)；前端目录分层见
> [spec-libci-ui.md](../libci-spec/ui.md)；组件级用法见对应 skills。

## 分层原则

> 分层不是目录划分，是一组判据。以下各条决定「代码该落哪层」；动笔迟疑「属哪层」即越界信号。

- **边界清晰，不越界**：上层不越级，下层不反向依赖，基础设施零业务依赖。
  - 各层职责见 [各层职责](#各层职责)。
  - 跨聚合读取 / 装配按约定归位，不逃逸。
- **唯一权威**：每份数据、逻辑、契约只有一处权威来源。
  - 不复制，不影子缓存。
  - 状态权威在状态 / 领域层，UI 只派生不持有。
  - 前端落法见 [spec-libci-ui 二、前端分层架构](../libci-spec/ui.md#二前端分层架构)。
- **职责与契约**：层以契约界定，调用方依赖接口 / 出参 / 语义而非实现。
- **分类学**：同概念全仓用词一致，不留多拼写 / 多译法（权限码、状态枚举、领域术语）；新概念先归位既有分类。

## 分层架构

```text
api/  ──(跨聚合编排 / 领域状态机写入)──→  biz/ 、 service/  ─┐
   │                                                      ├─→  repository/dao/
   └────(单聚合 CRUD / 只读查询)──────────→  repository/dao/ ─┘
                                ↓
                          infrastructure/
```

> - **单聚合 CRUD / 只读查询**：`API → Repo → Dao`。
> - **跨聚合编排 / 领域状态机写入**：`API → Biz/Service → Repo → Dao`。
> - 单聚合 CRUD 与只读查询可直接注入 Repository，不必经 Service；无跨聚合编排时 Service 仅转发，不增加约束。
> - 不得直接注入 DAO 或 Infrastructure。

## 各层职责

| 层             | 允许                                                                       | 禁止                                                                                                                                                  |
|----------------|----------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------|
| API            | 参数校验、协议转换、调 Service 处理跨聚合编排 / 领域状态机写入，或 Repository 处理单聚合 CRUD 与只读查询 | 业务逻辑、直接调 DAO 或基础设施                                                                                                                       |
| Biz / Service  | 跨领域编排、业务决策；跨聚合写入与领域状态机命令路径承载方                 | 原始 SQL、越级调 DAO，须经 Repo；本仓例外见 [spec-libci-arch](../libci-spec/arch.md)「Repository 层（本仓落法）」                                      |
| Repository     | 单聚合 CRUD、事务管理、领域守卫、FK→引用 VO 装配                           | 跨聚合编排、直接暴露 jOOQ DSL，禁令见 [spec-libci-arch](../libci-spec/arch.md)「专用禁止项」                                                          |
| Infrastructure | 接收原始类型参数                                                           | 访问业务层                                                                                                                                            |

## 依赖方向

- 上层可依赖下层，下层不可依赖上层。
- Infrastructure 零耦合业务层，只收原始类型。

## 配置管理

| 规则   | 说明                                              |
|--------|---------------------------------------------------|
| 形式   | Java `record` + `@ConfigurationProperties`        |
| 注入   | constructor injection                             |
| 类型   | 强类型，如 `Duration` / `DataSize`，避免 `String` |
| 默认值 | 在 `.yml` 定义，不在 Java 硬编码                  |

> 形式与校验注解，如 `@ConfigurationProperties` / `@Validated` / `@NotNull` / 嵌套 record，用法见
> [props skill](../skills/java/spring/SKILL.md)。
