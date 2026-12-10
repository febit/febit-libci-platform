---
name: 工作流客户端（libci-workflow-client）
description: libci-workflow-client 设计入口：生成的 workflow REST 客户端与传输层装配；职责与去向在此登记。
---

# Workflow Client（libci-workflow-client）

## 定位

`libci-workflow-client` 是消费方调用 workflow 的通道：客户端接口由公共 REST 客户端生成器产出，模型复用 workflow-contract。

## 职责面

- **生成的客户端接口** — 把 workflow 端点映射为可调用接口，随源码生成
- **传输层装配** — baseUrl、HTTP 分组、调用日志、错误归一化（错误走统一响应体）
- **集成凭据** — 固定 token / 内部令牌 / 自签 JWT 的降级与续期
- **上下文传播** — request-id、actor、Bearer token 透传

## 设计去向

| 关注点                                     | 去向                                                                        |
|--------------------------------------------|-----------------------------------------------------------------------------|
| 服务间调用契约（形态、DTO 位置、响应约束） | [spec-libci-arch](../../../.agent/libci-spec/arch.md)「端点形态与协议镜像」 |
