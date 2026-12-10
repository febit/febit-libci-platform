---
name: 集成面应用装配（libci-integration）
description: 集成面应用装配（libci-integration）：只装配 Webhook / Runner 协调端，端点与业务均落各库模块。
---

# 集成面应用装配（libci-integration）

## 定位

`libci-integration` 是集成面应用：仅装配 boot / [Webhook](../mechanisms/webhook/README.md) / Runner 协调端。本模块只留主类与
Springdoc 配置，端点与业务都落各库模块、不回填。执行真相见 [workflow](../mechanisms/workflow/README.md)，投递边界见各机制篇。

## 装配与去向

本模块自身只有应用主类与 Springdoc 配置；下表的端点 / 业务均落各库模块：

| 关注点           | 去向                                                                                                            |
|------------------|-----------------------------------------------------------------------------------------------------------------|
| 北向执行状态查询 | [execution-status-api](../mechanisms/execution-status-api.md)（workflow 权威面 + console 读模型面，不在本模块） |
| 入站 Webhook     | [mechanisms/webhook](../mechanisms/webhook/README.md)（独立机制，仅在此装配）                                   |
| Runner 协调端    | [job-dispatch](../mechanisms/runner/job-dispatch.md)（独立机制，仅在此装配）                                    |

## 范围边界

- Webhook 与 Runner 协调端是独立机制，本模块只做应用装配，不重写其领域契约。
- 通知出站投递、原生 Git 实例事件流（平台内纳管的实例走原生对接）不在本模块。
- 密钥 / 证书存储仅持有引用。
