---
name: 业务域设计（Domains）
description: 业务域设计入口：合并后端领域契约与前端页面形态；按任务链分组并给出存储与模块交叉视图，资源生命周期按资源拆篇。
---

# 业务域设计（Domains）

## 定位

按 **业务域**
组织的设计：一般每域一篇，同时承载「领域契约（后端）」与「前端形态（页面）」两侧，是该域的唯一权威；资源生命周期按资源拆篇，由
[总索引](05-lifecycle/00-resource-lifecycle.md)统一导航。与按代码模块分的目录（[console](../modules/console.md)、[console-ui](../modules/console-ui.md)）交叉。

主索引按 **读者任务链**分组（谁与容器 → 接入与配置 → 执行与观测 → 治理与运维 → 资源生命周期）；另给
[存储归属](#按-ddl-schema-反查)与[代码模块](#按代码模块反查)两个交叉视图，供从表名或从实现侧反查域文档。交叉视图只导航，不另立权威。

领域总览与域间关系见 [console](../modules/console.md) 的子域地图与关系总览。

## 业务域索引

### 一、身份与组织 —— 谁、在哪个容器工作

| 域             | 设计入口                                                 | 覆盖                                            |
|----------------|----------------------------------------------------------|-------------------------------------------------|
| 账号           | [account.md](01-identity/account.md)                     | 账号与平台权限码、登录态                        |
| 头像           | [avatar.md](01-identity/avatar.md)                       | 原始图 / 选区 / 派生 / 版本、两档与缓存击穿     |
| 签发凭据       | [issued-credential.md](01-identity/issued-credential.md) | 签发台账、代际互斥、到期视图、撤销生效依据      |
| 项目空间       | [space.md](01-identity/space.md)                         | 空间聚合、树无环、空子树删除；运维树视图        |
| 项目           | [project.md](01-identity/project.md)                     | 项目聚合、可见性、归档；协作面与治理面          |
| 项目设置       | [project-settings.md](01-identity/project-settings.md)   | 三区结构、危险动作确认梯度、归档与改路径的代价  |
| 项目成员       | [members.md](01-identity/members.md)                     | 成员聚合、批量邀请、全量替换、最后 Owner 保护   |
| 角色梯度       | [roles.md](01-identity/roles.md)                         | L0–L3 能力矩阵、正交取最高 / 并集、exactly 覆盖 |
| 个人关注与置顶 | [star.md](01-identity/star.md)                           | star ≠ pin、场景受控、置顶有序数组              |

### 二、接入与配置 —— 把代码接进来、配好运行输入

| 域       | 设计入口                                          | 覆盖                                               |
|----------|---------------------------------------------------|----------------------------------------------------|
| Git 实例 | [git-instance.md](02-integration/git-instance.md) | 实例连接、只启停不删除                             |
| 仓库导入 | [repo-import.md](02-integration/repo-import.md)   | 四类凭据、OAuth + 委托令牌、bot 派生、两条导入路径 |
| 仓库主页 | [repo-home.md](02-integration/repo-home.md)       | ref / commit 直读与回退链、来源开关、页面下钻      |
| 仓库集成 | [webhooks.md](02-integration/webhooks.md)         | 订阅卡片、粗粒度事件、ref 过滤与一次性令牌         |
| 仓库配置 | [ci-config.md](02-integration/ci-config.md)       | 仓库聚合与唯一性、CI 九键、凭证三态、解绑非删除    |
| CI 变量  | [ci-variable.md](02-integration/ci-variable.md)   | 三级归属、合成算法、命名空间、标记与脱敏           |
| 执行资源 | [runner.md](02-integration/runner.md)             | 两层归属 / 三层 scope、令牌、状态与可见性          |

### 三、执行与观测 —— 跑起来看什么、排什么

| 域             | 设计入口                                              | 覆盖                                       |
|----------------|-------------------------------------------------------|--------------------------------------------|
| 流水线与作业   | [pipeline-job.md](03-execution/pipeline-job.md)       | 三层数据来源、干预代理、列表卡片时间线     |
| 流水线详情     | [pipeline-detail.md](03-execution/pipeline-detail.md) | RAG 健康度、DAG 依赖图、制品读取与失败语义 |
| 作业日志       | [job-trace.md](03-execution/job-trace.md)             | SSE 帧与游标、连接状态机、断点续传         |
| 作业规约       | [job-spec.md](03-execution/job-spec.md)               | 前端 JobSpec 契约字段分组（无独立视图）    |
| 项目动态       | [activity.md](03-execution/activity.md)               | 事件族、append-only、VO 契约与表格视图     |
| Holdout 异常账 | [holdout.md](03-execution/holdout.md)                 | 驻留待对账异常账、同步与删除               |

### 四、治理与运维 —— 审计、快照与管理员操作

| 域       | 设计入口                                          | 覆盖                                             |
|----------|---------------------------------------------------|--------------------------------------------------|
| 系统审计 | [audit.md](04-governance/audit.md)                | 治理事件采集、独立留存、同源异面、只读检索       |
| 系统信息 | [system-info.md](04-governance/system-info.md)    | 分类体系、敏感掩码、白名单展示与手动刷新         |
| 平台运维 | [admin-area.md](04-governance/admin-area.md)      | 治理对象分面、Admin 门槛、写必审计、危险操作约束 |
| 工作台   | [workspace.md](04-governance/workspace.md)        | 首页三区与纯本地偏好                             |

### 五、资源生命周期 —— 停用、删除与归档

| Topic        | 入口                                                                           | 覆盖                                                      |
|--------------|--------------------------------------------------------------------------------|-----------------------------------------------------------|
| 资源生命周期 | [05-lifecycle/00-resource-lifecycle.md](05-lifecycle/00-resource-lifecycle.md) | 资源 × 动作 × 模块矩阵、归档 / 删除处置对照、复杂逻辑分流 |
| 项目删除     | [01-project.md](05-lifecycle/01-project.md)                                   | 删除定义、处置对照、顺序与完成判据                      |

## 按代码模块反查

域文档是领域权威，实现按代码模块分工：控制台宿主与子域全景见 [console](../modules/console.md) 的子域地图，
前端组件与页面形态的骨架见 [console-ui](../modules/console-ui.md)；其余模块（[common](../modules/common.md)、
[boot](../modules/boot.md)、[workflow](../mechanisms/workflow/README.md)、
[runner-coordinator](../modules/runner-coordinator.md)、
[webhook](../mechanisms/webhook/README.md)）承载契约、装配与机制，模块职责全表见
[设计总入口](../README.md) 的模块职责索引。

## 边界

- 传输基础设施（实时推送通道、订阅协议）不按业务域组织，见 [console/realtime](../mechanisms/realtime.md)。
- 跨模块的运作机制（状态机、守护、清理）归 [workflow](../mechanisms/workflow/README.md)；本文只写业务域的契约与形态。
- 用户验收见 [story](../../story/README.md)。
