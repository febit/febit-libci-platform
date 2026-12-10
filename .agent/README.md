---
name: .agent — 指南索引
description: 概念指南、skill、模板等规范资产的索引入口。
---

# .agent — 指南索引

> 编写规范：指南见 [guides/README.md](guides/README.md)，skill 见 [skills/authoring.md](skills/authoring.md)。

## 概念指南（如何设计 / 如何组织）

| 指南                                                    | 独有职责                                                                            |
|---------------------------------------------------------|-------------------------------------------------------------------------------------|
| [architecture](guides/architecture.md)                  | 分层架构、配置管理（通用）                                                          |
| [spec-libci-arch](libci-spec/arch.md)                   | 本仓后端：模块拆分与依赖、分层落法与装配、端点形态、聚合边界、构建命令              |
| [spec-libci-arch-scaffold](libci-spec/arch-scaffold.md) | 新增 / 大改后端功能的**操作手册**：分层落点、强制流程、模块归属（改现有功能不必读） |
| [coding-java](guides/coding-java.md)                    | Java：空安全、命名、风格、卫语句、禁止项                                            |
| [coding-vue-ts](guides/coding-vue-ts.md)                | 前端：类型严格性、命名、SFC 风格、响应式、禁止项（通用）                            |
| [spec-libci-ui](libci-spec/ui.md)                       | 本仓前端红线：架构原则、本仓约定、目录分层、落法锚点                                |
| [spec-libci-ui-scaffold](libci-spec/scaffold.md)        | 新增 / 大改前端页面的**操作手册**：对齐原则、强制流程、技术栈（改现有页面不必读）   |
| [i18n-keys](guides/i18n-keys.md)                        | 前端 i18n key 的点分层级：顶层封闭集、归属判据、各顶层范式                          |
| [validation](guides/validation.md)                      | 表单字段校验分层对齐：后端 Form/Filter 与前端共享 schema 同口径                     |
| [code-comment](guides/code-comment.md)                  | 注释统一规范（原则 / 值得写 / 禁令 / 分档）                                         |
| [reliability](guides/reliability.md)                    | 幂等性、错误处理、日志                                                              |
| [database](guides/database.md)                          | 主键、DDL 规范、Schema 变更、JOOQ 红线                                              |
| [testing](guides/testing.md)                            | 测试类型、组织命名、断言、种子数据、Mock 与集成测试、表驱动                         |
| [documentation](guides/documentation.md)                | 改 `doc/**/*.md` 的硬约束（设计原则 / 防腐分流 / 类型路由 / 排版）                  |

> 写「怎么用」进 `.agent`，写「为什么」进 `doc/design/`。
> - guide → 红线
> - skill → 用法
> - templates → 脚手架与样例
> - 单组件规格 → skill（如 [ActionButton 着色](skills/frontend/naiveui/references/action-button-theme.md)）
> - 第三方工具 / 框架的用法约定与参考 → skill，不设额外的指南分类

## 模板与样例

> 脚手架与范式样例的完整清单及每文件红线见 [templates/README.md](templates/README.md)（唯一权威）；
> [AGENTS.md 范式样例速查](../AGENTS.md) 镜像其条目。新增 / 删除模板按 `templates/README.md` 同步。

## Skills（按需加载）

skill 清单见 [skills/README.md](skills/README.md)（唯一权威）；references 由各 `SKILL.md` 登记。

> 加载路由见 [AGENTS.md](../AGENTS.md)「按场景必读」表（唯一权威）。

## 收尾校验

改目录结构 / 增删文件后跑 `.libci/devkit doc check`，按下表各校验项逐项过：

| 检查        | 校验                                                                      |
|-------------|---------------------------------------------------------------------------|
| 链接        | 断链 / 锚点缺失                                                           |
| 可达性      | 从 `AGENTS.md` 出发能否走到每份文档                                       |
| frontmatter | 必填项 `name` 与 `description` 非空                                       |
| 表格        | 分隔行与列数一致，缺列即失败                                              |
| 符号        | 正文点名的全限定类型在源码中存在；外部依赖仓经 `DEVKIT_SOURCE_ROOTS` 接入 |

新增索引项 **必须写成可跳转链接**，不能写反引号纯文本——纯文本对校验不可见，Agent 也拼不出路径。
