---
name: 前端模块（libci-console-ui）
description: 前端设计入口：信息架构骨架、基础类型契约与各业务域形态索引。
---

# 前端模块（libci-console-ui）

## 定位

控制台前端设计：各业务域的 **用户可见形态**及取舍，以及承载这些形态的信息架构骨架与基础类型契约。

相邻文档：

- 编码红线的可执行形态（本仓）→ [spec-libci-ui](../../../.agent/libci-spec/ui.md)（通用 Vue/TS
  红线 → [coding-vue-ts](../../../.agent/guides/coding-vue-ts.md)）
- 组件 / 取数 / 状态 / 反馈的用法 → [frontend skill](../../../.agent/skills/frontend/SKILL.md)

## 骨架与契约

| 文件                                                                          | 用途                                                                                      |
|-------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------|
| [principles.md](../mechanisms/console-ui/principles.md)                       | 取舍依据：贯穿全集的前端架构 why（区别于 `AGENTS.md` 的跨栈「设计原则」）                 |
| [ts-foundation.md](../mechanisms/console-ui/ts-foundation.md)                 | 基础类型契约的唯一权威：权限码、状态机、异步流、错误模型                                  |
| [interface-naming.md](../mechanisms/console-ui/interface-naming.md)           | 参数命名约定：组件 / composable 接口命名的 why 与可迁移判据（可执行红线在 spec-libci-ui） |
| [framework/layout.md](../mechanisms/console-ui/framework/layout.md)           | 信息架构脊柱：四大框架、物理隔离、路由锚点、功能归属决策树                                |
| [framework/session.md](../mechanisms/console-ui/framework/session.md)         | A 框架的登录形态与会话契约：两步登录、登出触发、跨标签与回跳门禁                          |
| [framework/data-source.md](../mechanisms/console-ui/framework/data-source.md) | 数据源骨架：三层结构、拦截层职责、缓存与实时同步                                          |
| [framework/realtime.md](../mechanisms/console-ui/framework/realtime.md)       | 实时总线：只服务运行态、订阅登记与重放、引用计数归属与断线取舍                            |
| [framework/form-draft.md](../mechanisms/console-ui/framework/form-draft.md)   | 草稿子系统：触发源归属、五态生命周期、两条职责流与装载相位                                |
| [framework/theme-i18n.md](../mechanisms/console-ui/framework/theme-i18n.md)   | 主题令牌、国际化、无障碍                                                                  |

> 动作按钮的着色语义与防彩虹纪律属 **用法约定**，已归
> [naiveui skill](../../../.agent/skills/frontend/naiveui/references/action-button-theme.md)，不在此列。

## 业务域

下表列各域的前端形态与所属框架，设计入口见 [domains](../domains/README.md)。

| 文件                                                                      | 框架  | 用途                                                                             |
|---------------------------------------------------------------------------|-------|----------------------------------------------------------------------------------|
| [domains/space.md](../domains/01-identity/space.md)                       | D     | 项目空间：树形寻址、级联删除与软删除的分野、用户↔运维双视角                      |
| [domains/project.md](../domains/01-identity/project.md)                   | C / D | 项目：full-path 寻址、可见性、角色只作展示、协作面与治理面                       |
| [domains/account.md](../domains/01-identity/account.md)                   | B / D | 账号与平台权限：管理员由平台权限码定义，不由账号名定义                           |
| [domains/workspace.md](../domains/04-governance/workspace.md)             | B     | 工作台：首页三区分工、资料的可改边界、设备级偏好与速览不跳转的取舍               |
| [domains/members.md](../domains/01-identity/members.md)                   | C     | 项目成员：多账号多角色批量邀请、编辑即全量替换、角色只作展示                     |
| [domains/project-settings.md](../domains/01-identity/project-settings.md) | C     | 项目设置：三区结构、危险动作的确认梯度、归档与改路径的代价                       |
| [domains/runner.md](../domains/02-integration/runner.md)                  | C / D | Runner：归属范围、启用 / 注销、心跳在线、锁定约束、令牌轮换                      |
| [domains/git-instance.md](../domains/02-integration/git-instance.md)      | D     | Git 实例：只启停不删除，避免下游悬空引用                                         |
| [domains/ci-variable.md](../domains/02-integration/ci-variable.md)        | C / D | CI 变量：三级作用域、命名空间与「可用但不可见」的脱敏机制                        |
| [domains/star.md](../domains/01-identity/star.md)                         | B / C | 个人关注与置顶：星标打标与有序置顶区，二者独立                                   |
| [domains/pipeline-job.md](../domains/03-execution/pipeline-job.md)        | C     | 执行与作业：聚合层级、派生状态机、列表为何用卡片时间线                           |
| [domains/pipeline-detail.md](../domains/03-execution/pipeline-detail.md)  | C     | 流水线详情页：RAG 健康度、DAG 依赖图、节点详情面板                               |
| [domains/job-spec.md](../domains/03-execution/job-spec.md)                | —     | 作业规约：执行 / 流程控制 / 交付三组语义（无独立视图）                           |
| [domains/job-trace.md](../domains/03-execution/job-trace.md)              | C     | 实时日志：三通道、断点续传游标、连接状态机                                       |
| [domains/repo-home.md](../domains/02-integration/repo-home.md)            | C     | 仓库主页：身处项目布局（C）之内的二级下钻，按 `gitRepoId` 聚合各子域，不逃逸框架 |
| [domains/repo-import.md](../domains/02-integration/repo-import.md)        | C     | 仓库列表与两条导入路径：手工填写与授权挑选，授权跨标签接力的可见后果             |
| [domains/ci-config.md](../domains/02-integration/ci-config.md)            | C     | 仓库配置：CI 九键逐项保存、凭证三态、解绑而非删除                                |
| [domains/webhooks.md](../domains/02-integration/webhooks.md)              | C     | 仓库集成：卡片式订阅、粗粒度事件、ref 过滤预览与一次性令牌                       |
| [domains/activity.md](../domains/03-execution/activity.md)                | C     | 项目动态：时间线卡片、四维语义、无关键字检索与游标分页                           |
| [domains/admin-area.md](../domains/04-governance/admin-area.md)           | D     | 运维区容器：进入条件、页面清单与归属、只读页不渲染编辑控件                       |
| [domains/audit.md](../domains/04-governance/audit.md)                     | D     | 系统审计：与动态同构的只读检索面、对象不链、不提供导出                           |
| [domains/system-info.md](../domains/04-governance/system-info.md)         | D     | 系统信息：白名单类目、敏感值不可揭示、连通性三态与手动刷新                       |
| [domains/holdout.md](../domains/03-execution/holdout.md)                  | D     | Holdout：驻留待对账的异常账，只有同步与删除两个动作                              |

框架列对应 [layout](../mechanisms/console-ui/framework/layout.md) 的四大框架：A 登录、B 工作台、C 项目主页、D 运维区。

## 不写清单

以下主题不进本目录：

- **404 页**：不设，未匹配路径的兜底见 [layout 路由约定](../mechanisms/console-ui/framework/layout.md#路由约定)。
- **`devkit/` 与 OAuth 回调页**：开发工具与三方回调中转，用户不可主动到达。
