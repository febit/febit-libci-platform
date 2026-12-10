---
name: 测试支撑（libci-test-support）
description: libci-test-support 设计入口：测试夹具（真库/种子/配置基线/mock/JSON 断言）；职责与去向在此登记。
---

# Test Support（libci-test-support）

## 定位

`libci-test-support` 是测试夹具库，供需要真库测试的模块作为测试依赖引入。

## 职责面

- **真库夹具** — Postgres / Valkey 的 Testcontainers 扩展、测试服务器封装、注解式入口
- **种子数据** — 跨模块复用的共享基线
- **配置基线断言** — 校验配置清单的 import 顺序与键覆盖关系
- **轻量 mock** — 依赖提供者与响应对象的模拟工厂
- **JSON 断言** — 出站响应断言夹具

## 设计去向

| 关注点                 | 去向                                         |
|------------------------|----------------------------------------------|
| 后端测试五档选型与装配 | [testing](../../../.agent/guides/testing.md) |
