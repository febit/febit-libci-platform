---
name: 事件体系
description: 事件来源与流转、消息契约、消费拓扑与可靠性。
---

# 事件体系

## 设计原则

| 原则            | 说明                                                                                             |
|-----------------|--------------------------------------------------------------------------------------------------|
| 状态权威在 etcd | 事件只是"状态变更通知"，不是状态来源；CDC 从 etcd 变更流捕获，与落盘同源                         |
| 可靠投递        | RabbitMQ 持久化 + 消费 ack + 重试 + DLQ，at-least-once；消费者异常进 DLQ，不静默吞               |
| 幂等去重        | 事件携带 `revision`，消费者以 `revision` 守卫去重，天然适配 at-least-once 重复                   |
| 顺序性          | 每队列单消费者保序；同路由键按 `revision` 单调；跨队列（pipelines/stages/jobs 相互独立）无需保序 |
| 扇出复用        | 共享 topic 交换机按路由键扇出到多用途队列                                                        |

## 事件来源与流转

```text
etcd 状态变更（running/pipelines、running/stages、running/jobs、running/runners）
   │ 变更流（独立 CDC 桥接组件发布）
   ▼
RabbitMQ topic 交换机（持久化）
   ├─ running.pipelines / stages / jobs ─▶ 持久化队列   ─▶ 持久化消费者   ─▶ DB 落库
   ├─ running.pipelines / stages / jobs ─▶ 指标队列     ─▶ 指标消费者     ─▶ Micrometer
   ├─ running.stages / jobs           ─▶ 生命周期队列 ─▶ 生命周期推进消费者 ─▶ 流水线 / 阶段推进
   └─ running.pipelines / jobs / runners ─▶ guard 队列 ─▶ 守护消费者 ─▶ 布防 / 纠正
```

## 消息契约

| 项              | 取值                                                                        | 说明                                                                                                                                 |
|-----------------|-----------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------|
| 交换机          | 共享 topic 交换机（持久化）                                                 | 全部用途共用，按路由键扇出                                                                                                           |
| 路由键          | `running.pipelines` / `running.stages` / `running.jobs` / `running.runners` | `running.relations` 暂无对应事件；`running.runners` 仅推导 `RunnerHeartbeatLostEvent` 进 guard 队列                                  |
| 消息体          | `rule / kind / key / value / prevValue / revision / ...`                    | `key` 为裁剪命名空间的逻辑 key；`value` / `prevValue` 经各 Store 编解码器解析；`revision` = etcd modRevision；`kind` ∈ {PUT, DELETE} |
| DELETE / 脏数据 | 转换为 null                                                                 | 直接 ack 丢弃，不进 DLQ（无业务含义 / key 解析失败）                                                                                 |

## 事件语义

- 状态事件：`PipelineStateChangedEvent` / `StageStateChangedEvent` / `JobStateChangedEvent`，均携带
  `stub / state / prev / revision`。
- 删除事件：`JobStateRemovedEvent`（作业状态 key 的 DELETE 推导，携带删除前最后状态）；`workflow` 内部各
  监听器不消费，供候选投影立即淘汰陈旧行，不必等下一次对账。
- 心跳失联事件：`JobHeartbeatLostEvent` / `RunnerHeartbeatLostEvent`（心跳 key DELETE 推导，进 guard 队列）。
- 事件由 CDC 桥从 etcd 变更推导，不再由业务主线发布；`revision` 守卫贯穿落库去重与顺序判断。

## 消费者链

| 消费者             | 输入路由键                 | 处理                                                                 | 失败处理                          |
|--------------------|----------------------------|----------------------------------------------------------------------|-----------------------------------|
| 持久化消费者       | pipelines / stages / jobs  | 解析事件 → `revision` 守卫落库（exec / stage / attempt patch）       | 重试超限 → 进 DLQ + 告警          |
| 指标消费者         | pipelines / stages / jobs  | 解析事件 → Micrometer 指标                                           | 重试超限 → 进 DLQ（指标可降级）   |
| 生命周期推进消费者 | stages / jobs              | 解析事件 → 驱动推进（stage 完成→推进 pipeline；job 完成→推进 stage） | 重试超限 → 进 DLQ                 |
| 守护消费者         | pipelines / jobs / runners | 解析事件 → 布防延迟队列 guard / 心跳失联复核                         | 重试超限 → 进 DLQ                 |
| 活动发布消费者     | pipelines                  | 解析事件 → 终态产生活动记录                                          | 重试超限 → 进 DLQ                 |
| 控制台实时消费者   | 三条 fanout                | 窄化为 UI 事件 → WebSocket 推送                                      | 解码失败丢弃；推送失败靠重连+快照 |
| Runner 候选投影    | `<topic>.jobs` fanout      | 状态变化入/出候选队列；删除事件立即淘汰陈旧行                        | 解码失败丢弃；差异靠周期对账      |

- 解码层失败统一在 `CdcConvert` 入口收口：返回 `null` 的输入（非 JSON、键不匹配、未知 rule、DELETE）由调用方直接 ack 丢弃、不进 DLQ，因为重试无意义；只有业务处理抛异常才重试，超限进 DLQ。

## 消费拓扑

| 项          | 说明                                                                                                                                                                                                                                                                                          |
|-------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 交换机      | 共享 topic 交换机（持久化），由配置指定                                                                                                                                                                                                                                                       |
| 队列        | 每用途独立队列（持久化、非排他、非自动删除）；队列名 = 基础名 + 用途后缀，由命名工厂统一派生                                                                                                                                                                                                  |
| 死信        | 每队列同构拥有自己的 DLX / DLQ（命名工厂派生 `.dlx` 后缀），处理异常超限后投递                                                                                                                                                                                                                |
| 绑定        | 持久化 / 指标绑 pipelines+stages+jobs；生命周期绑 stages+jobs；guard 绑 pipelines+jobs+runners                                                                                                                                                                                                |
| 并发        | 全局并发受限（非单消费者）                                                                                                                                                                                                                                                                    |
| 监听容器    | `default-requeue-rejected=false`：重试耗尽后由 DLX 收口，毒消息不回队；`missing-queues-fatal=false`：每实例队列（exclusive/autoDelete）在重连瞬间缺失时不停容器                                                                                                                               |
| 外部 fanout | 每类状态一条 fanout（`<topic>.pipelines/.stages/.jobs`），由 topic 按 routing key 转入。<br>消费方只声明自己的每实例队列（非持久、**独占**、autoDelete、单消费者）并绑到需要的 fanout。<br>独占是硬要求：RabbitMQ 4 默认拒绝非独占 transient 队列（`transient_nonexcl_queues`）。消费者见上表 |

## 可靠性

| 维度       | 机制                                                                                             |
|------------|--------------------------------------------------------------------------------------------------|
| 毒消息     | 解码失败在 `CdcConvert` 入口转 `null` 直接 ack；处理异常重试 3 次后拒绝且不回队，有 DLX 的进 DLQ |
| 重试 / DLQ | Spring AMQP 重试（指数退避）→ 超限丢弃重排 → 进 DLQ                                              |
| 拓扑声明   | 连接建立 / 恢复时幂等声明（交换机→队列→绑定）                                                    |
