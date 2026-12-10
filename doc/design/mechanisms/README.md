---
name: 运作机制（Mechanisms）
description: 运作机制设计入口：跨业务的流水线、Webhook、作业下发与共享契约；改机制前从此定位职责归属。
---

# 运作机制（Mechanisms）

## 定位

跨业务域的运作机制：不挂靠单一业务域，服务多个域的共同运行时。

## 机制索引

| 机制族         | 入口                                               | 范围                                                         |
|:---------------|:---------------------------------------------------|:-------------------------------------------------------------|
| 流水线生命周期 | [workflow/README.md](workflow/README.md)           | 触发与计划编译、状态机、存储、守护、持久化、清理、事件、重试 |
| Webhook 接入   | [webhook/README.md](webhook/README.md)             | 入站验签、事件归一化、触发载荷、仓库绑定鉴权                 |
| 作业下发       | [runner/job-dispatch.md](runner/job-dispatch.md)   | Runner 作业派发的 IO 接口                                    |
| 实时推送       | [realtime.md](realtime.md)                         | 实时通道、订阅协议与连接生命周期                             |
| 执行状态 API   | [execution-status-api.md](execution-status-api.md) | 北向执行状态查询契约                                         |

## 共享契约

| 文件                                                 | 用途                             |
|:-----------------------------------------------------|:---------------------------------|
| [common/error-contract.md](common/error-contract.md) | 错误契约：错误码与响应的跨端对齐 |
| [common/identity.md](common/identity.md)             | 认证身份与主体契约               |

## 前端框架机制

| 文件                                                                       | 用途                             |
|:---------------------------------------------------------------------------|:---------------------------------|
| [console-ui/principles.md](console-ui/principles.md)                       | 前端架构取舍依据                 |
| [console-ui/ts-foundation.md](console-ui/ts-foundation.md)                 | 权限码、状态机、异步流、错误模型 |
| [console-ui/interface-naming.md](console-ui/interface-naming.md)           | 组件与 composable 接口命名约定   |
| [console-ui/framework/layout.md](console-ui/framework/layout.md)           | 信息架构脊柱与路由锚点           |
| [console-ui/framework/session.md](console-ui/framework/session.md)         | 登录形态与会话契约               |
| [console-ui/framework/data-source.md](console-ui/framework/data-source.md) | 三层取数骨架与缓存同步           |
| [console-ui/framework/realtime.md](console-ui/framework/realtime.md)       | 实时总线与订阅登记               |
| [console-ui/framework/form-draft.md](console-ui/framework/form-draft.md)   | 草稿子系统与五态生命周期         |
| [console-ui/framework/theme-i18n.md](console-ui/framework/theme-i18n.md)   | 主题令牌、国际化与无障碍         |

## 边界

- 业务域的契约与页面形态归 [domains](../domains/README.md)。
- 各代码模块的职责索引归 [设计总入口](../README.md) 的模块表。
