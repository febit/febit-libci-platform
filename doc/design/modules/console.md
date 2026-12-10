---
name: 控制台领域定义（Console Domain）
description: 控制台领域全景：子域地图、关系总览与各域设计入口索引。
---

# 控制台领域定义（Console Domain）

## 定位

控制台模块全景：本文给模块定位、跨模块依赖与装配关系；各领域契约与页面形态见 [domains](../domains/README.md) 对应篇，本文不重复展开领域规则，运行态推进也不在此域。

## 子域地图

| 子域                           | 聚合根                     | 职责                                                                                                | 明确不覆盖                                                                                                            |
|--------------------------------|----------------------------|-----------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------|
| 组织拓扑 (Topology)            | 项目空间 / 项目 / 项目成员 | 资源归属层级、访问主体与角色                                                                        | 用户认证（公共定义见 libci-common 的 `common/auth` / `domain/auth`，运行时见独立模块 `libci-boot`）、权限矩阵求值引擎 |
| 代码仓库 (Repository)          | 仓库                       | **CI/CD 源头实体**：对接 Git 实例与路径、默认分支；CI 配置/变量/保护/Webhook/流水线的锚点与导航枢纽 | Git 对象存储、代码扫描                                                                                                |
| CI 设置 (CiSettings)           | 仓库 CI 设置               | 流水线基础配置的来源与合成                                                                          | 作业级脚本执行（运作机制见 [workflow](../mechanisms/workflow/README.md)）                                             |
| CI 变量 (CiVariable)           | 变量 + 变量解析            | 分层变量的定义、覆盖与解析                                                                          | 密钥保管（仅引用外部 Secret 存储）                                                                                    |
| 项目成员角色 (Roles)           | 角色梯度（随项目成员）     | 角色能力边界与角色变更模式                                                                          | 平台级系统管理员、分支级细粒度权限（见 [workflow](../mechanisms/workflow/README.md)）                                 |
| 个人关注与置顶 (Star/Pin)      | 关注                       | 账号级项目/仓库关注（打标无排序）<br>置顶：每用户每类型每场景一行有序数组，可重排；场景受控<br>独立 | 独立关注夹页面、跨用户计数（详见 [star](../domains/01-identity/star.md)）                                             |
| 项目动态 (Activity)            | 项目动态条目               | 单项目内跨子域事件流的采集与只读查询                                                                | 空间级 / 系统级审计（见 [audit](../domains/04-governance/audit.md)）、用户写接口                                      |
| 仓库主页概览 (Repo Home)       | 无（只读投影）             | 单仓库的 ref / commit 摘要与展示契约                                                                | 文件浏览、diff、代码托管、ref 创建与保护规则                                                                          |
| 流水线与作业（Console 侧）     | 无（投影 + 代理）          | 运行态观测、干预入口、实时日志与制品读取                                                            | 状态推进与 fate（见 [workflow](../mechanisms/workflow/README.md)）、日志正文与制品存储                                |
| 执行资源 (Runner)              | 系统 Runner / 仓库绑定     | 注册、仓库绑定、令牌轮换、可见性                                                                    | 调度决策（runner-coordinator）、执行器与镜像管理                                                                      |
| 系统审计 (Audit)               | 系统审计条目               | 平台治理事件的采集、读契约与独立留存                                                                | 项目内动态（见 [activity](../domains/03-execution/activity.md)）、随业务对象消亡                                      |
| 系统信息 (System Info)         | 无（只读快照）             | 运行时配置与中间件状态的分类、敏感掩码与连通性                                                      | 配置编辑 / 热更新、明文揭示、监控趋势（Prometheus / Actuator 服务运维）                                               |
| 平台运维 (Platform Admin)      | 无（治理面）               | Git 实例、系统变量、Bot 令牌、权限授予、跨租户治理                                                  | 项目内业务操作、运行态推进                                                                                            |
| 头像 (Avatar)                  | 无（主体属性）             | 原始图 / 选区 / 现算派生 / 版本的领域关系与取舍                                                     | 独立聚合、图库、内容审核（详见 [avatar](../domains/01-identity/avatar.md)）                                           |
| 实时推送 (Realtime)            | 无（会话级临时态）         | 订阅三元组、引用计数、会话与断线重连语义                                                            | 会话持久化、前端总线（详见 [realtime](../mechanisms/realtime.md)）                                                    |
| 仓库快捷关联（Gitea / GitLab） | 导入会话（瞬时）           | OAuth 委托、候选仓库列出、绑定为平台仓库与凭据切换                                                  | 仓库后的持续同步（归 Webhook）、项目创建（详见 [repo-import](../domains/02-integration/repo-import.md)）              |
| 项目删除（生命周期）           | 项目                       | 删除语义、处置判定、撤销与完成判据                                                                  | 清退与留存（归外部运维；详见 [project-deletion](../domains/05-lifecycle/01-project.md)）                              |

## 关系总览

```text
项目空间 ProjectSpace (递归树, spaceId) ── 归属与访问的顶层
   └── 项目 Project (projectId, 属 1 空间) ── 归属容器：成员/角色、可见性、项目级默认
            ├── 项目成员 Project Members (project→subject:role)  ┐
            └── 仓库 Repository (gitRepoId, 1..n, 1 Git 实例) ★ 运作主体/导航枢纽
                 ├── CI 设置 CiSettings (1, 基础配置)            │
                 ├── CI 变量 (GIT_REPO 级, 覆盖上层) ←┘
                 ├── 保护分支/标签 (ref 维度门控)
                 ├── Webhook 订阅 (锚定 gitRepoId)
                 └── 流水线 Pipeline ── 按 (gitRepoId, ref) 跟踪
                       └── ref ∈ {分支, Tag} ★ 原生溯源坐标（CommitID 走独立 commitSha）
       系统级变量 CiVariable (SYSTEM) ──┐
       项目级变量 CiVariable (PROJECT) ─┴─ 向上解析合成 → 变量解析结果
```

## 详细设计索引

| 子域                           | 详细设计                                                  | 对齐 Story                                                                                                                                                                                                                                    |
|--------------------------------|-----------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 组织拓扑                       | [project](../domains/01-identity/project.md)              | [00](../../story/organization/00-project-space.md) / [01](../../story/organization/01-project.md) / [02](../../story/organization/02-space-members.md) / [05](../../story/account/05-avatar.md) + [角色梯度](../domains/01-identity/roles.md) |
| 项目删除（生命周期）           | [project-deletion](../domains/05-lifecycle/01-project.md) | [01](../../story/organization/01-project.md)                                                                                                                                                                                                  |
| 代码仓库                       | [ci-config](../domains/02-integration/ci-config.md)       | [01](../../story/organization/01-project.md) / [07](../../story/organization/07-repository.md)                                                                                                                                                |
| CI 配置                        | [ci-config](../domains/02-integration/ci-config.md)       | [03](../../story/organization/03-ci-config.md)                                                                                                                                                                                                |
| CI 变量                        | [ci-variable](../domains/02-integration/ci-variable.md)   | [04](../../story/organization/04-ci-variables.md) / [09](../../story/organization/09-ci-var-namespace.md)                                                                                                                                     |
| 项目成员角色                   | [roles](../domains/01-identity/roles.md)                  | [02](../../story/organization/02-space-members.md)                                                                                                                                                                                            |
| 个人关注                       | [star](../domains/01-identity/star.md)                    | [05](../../story/organization/05-star.md)                                                                                                                                                                                                     |
| 项目动态（Activity）           | [activity](../domains/03-execution/activity.md)           | [08](../../story/organization/08-activity.md)                                                                                                                                                                                                 |
| 仓库主页概览（可视化面）       | [repo-home](../domains/02-integration/repo-home.md)       | [07](../../story/organization/07-repository.md)                                                                                                                                                                                               |
| 流水线与作业（Console 侧）     | [pipeline-job](../domains/03-execution/pipeline-job.md)   | [01](../../story/pipeline/01-pipeline-view.md) / [02](../../story/pipeline/02-job-trace.md)                                                                                                                                                   |
| 系统审计（Audit）              | [audit](../domains/04-governance/audit.md)                | [07](../../story/account/07-platform-observation.md)                                                                                                                                                                                          |
| 系统信息展示（System Info）    | [system-info](../domains/04-governance/system-info.md)    | [07](../../story/account/07-platform-observation.md)                                                                                                                                                                                          |
| 执行资源（Runner）             | [runner](../domains/02-integration/runner.md)             | [00](../../story/runner/00-runner-management.md)                                                                                                                                                                                              |
| 平台运维（Platform Admin）     | [admin-area](../domains/04-governance/admin-area.md)      | [06](../../story/account/06-issued-credentials.md) / [07](../../story/account/07-platform-observation.md) / [08](../../story/account/08-admin-governance.md) / [09](../../story/pipeline/09-holdout.md)                                       |
| 头像（Avatar）                 | [avatar](../domains/01-identity/avatar.md)                | [05](../../story/account/05-avatar.md)                                                                                                                                                                                                        |
| 实时推送（Realtime）           | [realtime](../mechanisms/realtime.md)                     | [10](../../story/pipeline/10-realtime.md)                                                                                                                                                                                                     |
| 仓库快捷关联（Gitea / GitLab） | [repo-import](../domains/02-integration/repo-import.md)   | [06-webhooks](../../story/organization/06-webhooks.md) / [07](../../story/organization/07-repository.md)（场景 5）                                                                                                                            |

> 注：仓库的集成订阅（Webhook）由独立 [Webhook 机制](../mechanisms/webhook/README.md) 定义，不在本文范围。

## 范围边界

- 用户目录与认证（公共定义见 libci-common 的 `common/auth` / `domain/auth`，运行时见独立模块 `libci-boot`）
- 权限矩阵求值引擎（模型见 libci-common 的 `domain/access`，运行时见 `libci-boot`）
- 密钥 / 证书存储（变量仅持有引用）
- 运行态推进：状态机、fate、重试、清理（运作机制见 [workflow](../mechanisms/workflow/README.md)）；本域只做观测与代理、资源绑定与平台治理。
