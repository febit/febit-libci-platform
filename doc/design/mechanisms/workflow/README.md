---
name: 流水线生命周期
description: 流水线生命周期索引：按阅读顺序导航触发、状态机、存储、守护、持久化与清理等专题。
---

# 流水线生命周期

## 定位

流水线运作机制面的文档索引：按阅读顺序定位各专题；用户可视化操作面见 [console](../../modules/console.md)。

| 序号 | 标题                   | 文档                                                       | 内容                                                 |
|:----:|------------------------|------------------------------------------------------------|------------------------------------------------------|
| 00   | 触发与计划编译         | [00-trigger-and-plan.md](00-trigger-and-plan.md)           | 变量装配、配置编译、计划落库、etcd 初态与失败一致性  |
| 01   | 状态机定义             | [01-state-machine.md](01-state-machine.md)                 | 三层状态机定义、流转、联动、并发安全、重试恢复       |
| 02   | 运行时存储             | [02-runtime-storage.md](02-runtime-storage.md)             | ETCD Key 路径、Value 结构、并发控制 API、Lease       |
| 03   | 守护与纠错             | [03-guard.md](03-guard.md)                                 | 超时检测、异常纠正、Reconciler                       |
| 04   | 数据持久化             | [04-persistence.md](04-persistence.md)                     | 事件驱动 DB 落库 + 对账兜底                          |
| 05   | 资源清理               | [05-cleanup.md](05-cleanup.md)                             | 清理流水线：分布式锁、三步确认、失败转存             |
| 06   | 事件体系               | [06-events.md](06-events.md)                               | 事件发布时机、消费链、关键设计点                     |
| 07   | 手动重试               | [07-manual-retry.md](07-manual-retry.md)                   | RETRY_RESETTING 锁、级联恢复、与现有实现映射         |
| 08   | When 与 Fate           | [08-when-and-fate.md](08-when-and-fate.md)                 | when 语义、Stage 宿命（fate）双维度、dispatch 矩阵   |
| 09   | 受保护上下文（总览）   | [09-protected-context.md](09-protected-context.md)         | 判定真相、边界、索引                                 |
| 09a  | 受保护变量合成         | [09-protected-variables.md](09-protected-variables.md)     | 执行期变量合成、标记下发与静态加密（运作机制）       |
| 09b  | 手动作业确认与部署审批 | [09b-protected-manual-job.md](09b-protected-manual-job.md) | 作业维度 / 命名空间维度 / 审批维度的切分（运作机制） |
