---
name: 领域：项目（Project）
description: 项目域唯一权威：项目聚合、归档边界、可见性与删除语义边界的领域契约，及项目主页/治理面的前端形态。
---

# 领域：项目（Project）

> 项目挂在空间之下，是 CI 协作的核心单元。分 **用户协作视角**（项目主页）与 **全局治理视角**（运维区）。

## 领域契约（后端）

### 聚合根：项目 (Project)

- 标识：`projectId`（前端以 `full-path` 唯一寻址，`/-/` 之前是资源定位、之后是视图动作，见前端形态与
  [layout](../../mechanisms/console-ui/framework/layout.md)）
- 属性：名称、所属空间、关联仓库集合、默认可见性、归档状态、头像
- 关系：
  - 归属且仅归属一个项目空间
  - 一个项目对应 **多个仓库**
- 不变量：
  - 归档后禁止触发新流水线与集成写，基础信息仍可编辑；归档吊销项目与仓库 scope 凭据，但保留全部数据，解归档须重新签发凭据
  - 删除时成员行保留、仅随项目软删不可达，成员非空不拦截；删除的其余语义（入口终止、留存范围与归属）见
    [project-deletion](../05-lifecycle/01-project.md)

**为什么归档与删除分开**：归档是项目生命周期内的可逆开关——停下触发、吊销凭据但保留数据；删除是终止全部入口、资产转为不可达，
两者形态不同（见 [project-deletion](../05-lifecycle/01-project.md)）。把删除做成「归档 + 标记」，会让客户以为入口已关而实际仍在跑。最小门槛角色见
[space](space.md) 的关键规则表，删除全过程归 [project-deletion](../05-lifecycle/01-project.md)。

### 状态流转

```text
       创建           归档          解归档         删除(终止入口；成员行保留)
  (无) ──▶ 活跃 ─────────▶ 已归档 ───────▶ 活跃   　   └──▶ 已删除
```

### 派生资源

命名空间、仓库、流水线、CI 变量、Runner 绑定、成员——均从项目上下文派生，不再各自持有一份项目标识。

### 关联资源的处置形式

项目归档 / 删除对每类资源的处置、模块责任与只读边界，统一见 [资源生命周期](../05-lifecycle/00-resource-lifecycle.md)；本节不再复制对照表。

项目自身的状态边界仍由本页定义：归档可逆、基础信息仍可编辑但禁止触发与集成写，删除终止全部入口并软删项目行；两者的编排顺序见 [project-deletion](../05-lifecycle/01-project.md)。

## 前端形态（页面）

### 权限模型

- 项目能力码格式为「域 : 作用域 : 资源? : 动作」，当前项目的作用域以 `this`
  占位（格式约定见 [spec-libci-ui 四](../../../../.agent/libci-spec/ui.md)）。
- 角色梯度 **只用于展示与角标**（「至少 X 角色」），能力判定一律 `can(code)`；按角色名硬编码属反模式。

  **为什么**：角色梯度会演进，按名判定在角色模型变动时静默失效；能力码由后端铺平，按码判定才与后端同源（见 [principles](../../mechanisms/console-ui/principles.md)）。

- 成员角色梯度：VIEWER / DEVELOPER / MAINTAINER / OWNER（语义权威见 [roles](roles.md)，本文不重述）。
- 成员管理、设置、变量各有专属动作码，不靠角色名推断。

### 信息架构

- **协作面（项目主页）**：以 full-path 进入即建立项目上下文。各视图是同一上下文下的兄弟页，形态见各自域文档：作业与流水线
  [pipeline-job](../03-execution/pipeline-job.md)、命名空间 [ci-variable](../02-integration/ci-variable.md)、仓库 [repo-home](../02-integration/repo-home.md)、变量
  [ci-variable](../02-integration/ci-variable.md)、Runner [runner](../02-integration/runner.md)、动态 [activity](../03-execution/activity.md)，成员与设置见下文； **实时订阅只覆盖流水线 / 作业视图**（
  `useRealtimePipelines`），其余按页轮询。
- **成员页**：形态见 [members](members.md)，行为契约见 [story/organization/02](../../../story/organization/02-space-members.md)；角色梯度只作展示与角标，判定仍走能力码。
- **设置页**：形态见 [project-settings](project-settings.md)；归档与删除的边界见 [space](space.md) 与
  [project-deletion](../05-lifecycle/01-project.md)，不在本页另立一套删除语义。
- **治理面（运维区）**：「项目管理」提供跨空间的全局列表，列为名称 / fullPath / 所属空间 / 可见性 / 归档 / 根空间 /
  更新时间 / 操作；按项目维度治理，不依赖单个项目上下文。当前未提供批量动作。
- **归属决策**：凡是「单个项目内的协作」走协作面，「跨项目治理 /
  审计」走治理面（决策树见 [layout](../../mechanisms/console-ui/framework/layout.md)）。

### 项目概览

项目概览由身份头部（头像 / 可见性 / 归档角标 / 关注）、运行指标（总运行 / 运行中 / 成功 / 失败 / 已取消）、
最近动态（活动流）、最近提交（仓库提交速览）、活动热力图等 Widget 组成。

不内置「命名空间部署状态」「仓库 README 预览」这类聚合视图——它们各有承载视图，复制到概览只会让同一信息在两处各持一份真相。

### 列表类视图

写操作走写动作封装 + 写后失效（见 [data-source](../../mechanisms/console-ui/framework/data-source.md)）；筛选与分页由各视图的
`useOffsetTableSource` / `useCursorTableSource` 承接，URL 同步按需接线（不在本文定义范围）。

## 边界

- 项目动态是跨子域的 append-only 事件流，其事件模型定义在 [activity](../03-execution/activity.md)。
- 流水线与作业的运行态语义见 [pipeline-job](../03-execution/pipeline-job.md)。
