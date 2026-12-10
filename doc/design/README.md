---
name: 设计文档
description: 设计树入口：业务域、运作机制与模块职责三类设计的分流；改系统前从此定位职责归属。
---

# 设计文档

## 定位

按内容性质三分：领域契约与页面形态进 `domains/`，跨业务运作机制进 `mechanisms/`，纯代码模块职责索引进 `modules/`。改系统前先在此判定归属；进度与待修缺陷不进设计层。

模块划分与依赖方向见 [spec-libci-arch](../../.agent/libci-spec/arch.md)。

| 类       | 入口                                         | 内容                                            |
|----------|----------------------------------------------|-------------------------------------------------|
| 业务域   | [domains/README.md](domains/README.md)       | 每域一篇，合并后端领域契约与前端页面形态        |
| 运作机制 | [mechanisms/README.md](mechanisms/README.md) | 流水线、Webhook、作业下发、实时推送等跨业务机制 |
| 模块职责 | 见下方责任田                                 | 一模块一文件，按依赖 / 装配归为五块责任田       |

## 模块职责：责任田

模块明细按 **依赖方向与三个应用装配关系**归为五块责任田（权威划分见
[spec-libci-arch 的模块依赖 DAG](../../.agent/libci-spec/arch.md)）；每田下列模块级文档入口。

### 内核与运行时

被所有应用依赖的底座：共享定义与 auth / 基础设施运行时。

| 模块   | 入口                                   | 职责面                                                                                  |
|--------|----------------------------------------|-----------------------------------------------------------------------------------------|
| common | [modules/common.md](modules/common.md) | 共享内核：领域词汇、认证与授权契约、凭据与加密契约、基建原语、Web 与校验、持久化模型    |
| boot   | [modules/boot.md](modules/boot.md)     | auth 与基础设施运行时：认证授权、凭据生命周期、可观测、数据访问定制、加密、基础设施装配 |

### 执行真相与契约

流水线的状态机、跨进程契约与调用通道；`libci-workflow` 是唯一运行态真相。

| 模块              | 入口                                                         | 职责面                                                                                        |
|-------------------|--------------------------------------------------------------|-----------------------------------------------------------------------------------------------|
| workflow          | [workflow/README.md](mechanisms/workflow/README.md)          | **核心真相**：触发与计划编译、三层状态机、ETCD 存储、守护纠错、持久化、清理、事件、重试、fate |
| workflow-contract | [modules/workflow-contract.md](modules/workflow-contract.md) | 跨进程契约：CDC 编解码与事件、状态模型、存储键空间、跨服务传输模型                            |
| workflow-client   | [modules/workflow-client.md](modules/workflow-client.md)     | workflow 调用通道：生成的客户端接口、传输层装配、集成凭据、上下文传播                         |

### 集成接入

入站 IO 边界与集成面应用装配；由 `libci-integration` 装配成可运行应用。

| 模块               | 入口                                                           | 职责面                                                                         |
|--------------------|----------------------------------------------------------------|--------------------------------------------------------------------------------|
| webhook            | [mechanisms/webhook/README.md](mechanisms/webhook/README.md)   | **IO 接口**：入站 Webhook 验签、事件归一化、触发载荷与投递、仓库绑定鉴权       |
| runner-coordinator | [modules/runner-coordinator.md](modules/runner-coordinator.md) | **IO 接口**：Runner 注册、作业下发、心跳、状态回报、调度投影                   |
| integration        | [modules/integration.md](modules/integration.md)               | **集成面应用装配**：仅装配 webhook 与 runner-coordinator，端点与业务落各库模块 |

### 用户面

面向用户的控制面、前端与出站客户端；由 `libci-console` 装配成可运行应用。

| 模块       | 入口                                           | 职责面                                                                                            |
|------------|------------------------------------------------|---------------------------------------------------------------------------------------------------|
| console    | [modules/console.md](modules/console.md)       | **用户可视化面**：组织拓扑、仓库与导入、CI 配置与变量、角色、头像、动态、审计、系统信息、平台治理 |
| console-ui | [modules/console-ui.md](modules/console-ui.md) | **用户可视化面**：信息架构骨架、基础类型契约、各业务域用户可见形态                                |
| clients    | [modules/clients.md](modules/clients.md)       | 出站三方服务客户端：按服务分子包的 API、模型、凭据、HTTP 装配                                     |

### 工程保障

不参与运行时业务，服务构建期与测试期。

| 模块         | 入口                                               | 职责面                                                                                                         |
|--------------|----------------------------------------------------|----------------------------------------------------------------------------------------------------------------|
| test-support | [modules/test-support.md](modules/test-support.md) | 测试夹具：真库、种子数据、配置基线、轻量 mock、JSON 断言                                                       |
| arch-guard   | [modules/arch-guard.md](modules/arch-guard.md)     | 构建期架构门禁：模块拓扑、分层方向、聚合边界、权限认证、API 契约、编码与放置等规则族（清单以 arch-guard 为准） |

## 添加设计

- 新业务域 → `domains/` 每域一篇，登记到 [domains/README.md](domains/README.md)。
- 跨业务机制 → `mechanisms/`，登记到 [mechanisms/README.md](mechanisms/README.md)。
- 新代码模块的职责索引 → `modules/` 一模块一文件，按依赖 / 装配登记到本页对应责任田。
