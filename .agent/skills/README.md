---
name: 技能索引
description: skill 的登记索引：按目录列出一行一个 skill 的位置与职责；路由见 AGENTS.md，写法见 authoring.md。
---

# Skills

> 一行一个 skill，指向其 `SKILL.md`。加载路由见 [AGENTS.md](../../AGENTS.md)
> 「按场景必读」表（唯一权威）；编写规范见 [authoring.md](authoring.md)。
> 子能力与 references 由各 `SKILL.md` 登记。

## 分类

> 目录按 **所属工具 / 框架** 或 **领域子系统** 命名，不按用途命名。
> `testing/`、`doc-writing/`、`clean-code/` 是跨端方法论类，其余按技术栈。

### infra

| Skill                                                 | 职责                                     |
|-------------------------------------------------------|------------------------------------------|
| [etcd-lock](infra/etcd-lock/SKILL.md)                 | etcd 分布式锁：加锁协议、续租、崩溃安全  |
| [etcd-state-access](infra/etcd-state-access/SKILL.md) | etcd 状态存取：键设计、并发写入、一致性  |
| [delay-queue](infra/delay-queue/SKILL.md)             | 延迟队列：投递、消费、幂等与重投边界     |
| [scheduling](infra/scheduling/SKILL.md)               | 周期任务调度：选型、单节点约束、生命周期 |
| [gitlab-ci](infra/gitlab-ci/SKILL.md)                 | CI 配置组织：分层、复用、准入与演进      |

### java

| Skill                          | 职责                                             |
|--------------------------------|--------------------------------------------------|
| [febit](java/febit/SKILL.md)   | 统一响应与错误码、集合与 JSON 工具库             |
| [jooq](java/jooq/SKILL.md)     | jOOQ 读写：基类与选型、筛选排序、upsert、codegen |
| [lombok](java/lombok/SKILL.md) | Lombok 注解组合与建造者：record 优先、注解边界   |
| [spring](java/spring/SKILL.md) | Spring Bean 装配、配置属性、Web 端点与入参校验   |

### domain

| Skill                                              | 职责                                     |
|----------------------------------------------------|------------------------------------------|
| [activities](domain/activities/SKILL.md)           | 项目动态：data 载荷、发布时机、对象快照  |
| [enum-dictionary](domain/enum-dictionary/SKILL.md) | 枚举取值：形态选择、wire 值、字典与组件  |
| [permissions](domain/permissions/SKILL.md)         | 端点准入与资源鉴权：访问点、权限码、判定 |

### frontend

| Skill                                         | 职责                                   |
|-----------------------------------------------|----------------------------------------|
| [frontend](frontend/SKILL.md)                 | 前端总入口，按 ts / vue / naiveui 分流 |
| [frontend/ts](frontend/ts/SKILL.md)           | TS 与 i18n：类型、工具函数、错误文案   |
| [frontend/vue](frontend/vue/SKILL.md)         | Vue 页面：布局、路由、状态、取数、构建 |
| [frontend/naiveui](frontend/naiveui/SKILL.md) | Naive UI：组件、表格、表单与交互封装   |

### testing

| Skill                       | 职责                                                                                                                     |
|-----------------------------|--------------------------------------------------------------------------------------------------------------------------|
| [testing](testing/SKILL.md) | 测试分档与运行：后端按 JUnit、Mockito、TableTest、Spring Test、Testcontainers 分层，前端按 jsdom、Browser Mode、E2E 分层 |

### doc-writing

| Skill                               | 职责                                                             |
|-------------------------------------|------------------------------------------------------------------|
| [doc-writing](doc-writing/SKILL.md) | 文档写作与审查：类型路由、各类型参考结构、形状、句式、异味、优化 |

### clean-code

| Skill                             | 职责                                                                                              |
|-----------------------------------|---------------------------------------------------------------------------------------------------|
| [clean-code](clean-code/SKILL.md) | 写好代码的范式与诊断修复：命名、Javadoc、函数形状、类型护栏、错误契约、类边界、形状优雅、代码健康 |
