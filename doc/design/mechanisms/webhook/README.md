---
name: Webhook 接入（Webhook Integration）
description: Webhook 接入子域索引：边界状态、通用事件模型、触发载荷与仓库绑定鉴权。
---

# Webhook 接入（Webhook Integration）

## 定位

三方 Git 服务事件进入平台的 IO 边界：验签 → 归一化 → 映射为流水线源 → 交给 workflow 建计划。不持有执行真相，只转换协议、数据与边界状态。

## 阅读顺序

阅读顺序即依赖顺序：

| #  | 文档                                           | 回答什么                                                           |
|----|------------------------------------------------|--------------------------------------------------------------------|
| 01 | [01-integration.md](01-integration.md)         | 订阅行是什么、事件如何映射到流水线源、投递状态机与不变量           |
| 02 | [02-generic-event.md](02-generic-event.md)     | 跨平台事件归一成什么形状：`GitEvent` sealed 层级、方言翻译、不变量 |
| 03 | [03-trigger-payload.md](03-trigger-payload.md) | 触发消息的载荷、MQ 拓扑与 Provider 适配                            |
| 04 | [04-binding-auth.md](04-binding-auth.md)       | 投递如何定位到仓库、逐仓库鉴权与绑定 / 注册策略                    |

## 边界

- **上游**：仓库身份来自仓库导入（[repo-import](../../domains/02-integration/repo-import.md)）与仓库关联。
- **下游**：触发消息交给 workflow 建计划；执行真相与状态机见 [workflow](../workflow/README.md)。
- **不覆盖**：通知出站投递；原生 Git 实例之间的双向事件流。
