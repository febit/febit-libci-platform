---
name: Story 索引
description: Story 树入口：按用户可见域分流到各域索引；找某域行为契约时读。
---

# Story 索引

## 定位

按 **业务领域**组织（不按部署模块）：每个域一个索引，每篇 Story
只写用户或外部调用方可观测的行为契约；同一领域的「人操作面」与「外部调用方面」共处一个域。
机制、状态机与实现名归 [design](../design/README.md)，未定案需求归 [evolution](../evolution/README.md)。

| 域         | 索引                                          | 回答用户的问题                                                             |
|------------|-----------------------------------------------|----------------------------------------------------------------------------|
| 账号       | [account/README](account/README.md)           | 我是谁、能访问什么：登录、凭据、治理、资料、平台权限、头像                 |
| 组织与代码 | [organization/README](organization/README.md) | 我的空间 / 项目、成员、CI 配置 / 变量、仓库与代码源、关注 / Webhook 怎么配 |
| 流水线     | [pipeline/README](pipeline/README.md)         | 流水线怎么触发、跑、看、干预、容错与查状态                                 |
| 执行资源   | [runner/README](runner/README.md)             | Runner 怎么注册绑定、按什么协议对接                                        |

> 领域设计见 [design/README](../design/README.md)；写作规范见 [documentation](../../.agent/guides/documentation.md)。
