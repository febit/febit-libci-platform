---
name: 延迟队列
description: 写延迟投递或延迟触发的 Java 代码时读。职责是投递与消费边界：offer 与 offerAt 选型、ready 队列绑定、重复吸收；周期任务调度见 scheduling，拓扑设计见 references/delay-queue.md。
---

# 延迟队列

> 入口：`org.febit.common.rabbit.delay.RabbitDelayQueue`　`DelayQueueOptions.createQueue()`
> 定位：纯 spring-amqp 编程式延迟投递，在指定时刻触发一次动作，省掉 `x-delayed-message` 插件与自建 TTL 死信拓扑
> 不用它：周期轮询或租约续租 → [scheduling](../scheduling/SKILL.md)；需要取消、改期 → 消费侧按业务状态丢弃

## 子技能

- **投递协议** — 是什么：`RabbitDelayQueue` / `DelayMessage` / `DelayReceipt` / `DelayPolicy`
  - 何时用：首次接入、offer 与 offerAt 选型、排查到期未触发
  - 何时不用：只判该不该用延迟队列
  - 去哪看：[references/delay-queue.md](references/delay-queue.md)

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:-----|:---------------|
| ① | 投递前确认 ready 交换机、消费队列与绑定存在 | 到期消息不进 `props.delayQueue().job()`，`DelayedJobListener#on` 无调用 |
| ② | 消费侧吸收重复，组件只保证 at-least-once | 同一 `JobAttemptStub` 出现两次 `promoteDelayed`，日志两条 armed |
| ③ | 绝对时刻用 `offerAt` 或 `Builder.deadline` | `DelayReceipt.deadline()` 与 `JobState.delayedUntil()` 不一致 |
| ④ | 用户 header 不以 `x-febit-delay-` 开头 | `IllegalArgumentException: user header must not use reserved prefix 'x-febit-delay-'` |
| ⑤ | 队列 `name` 创建后不改 | 旧 wait 队列仍有在途消息，新队列没有 fired 指标 |
| ⑥ | 不把延迟队列当取消或改期手段 | `DelayedJobListener` 对终态 job 打出 failed to promote delayed job |

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:---------|:-------|:---------------------|
| 只有相对时长 | `offer(routingKey, body, delay)` | 就地，不新建队列 |
| 已知业务截止时刻 | `offerAt(routingKey, headers, body, deadline)` | 就地，不新建消息类型 |
| 需要 header、`jsonContent` 或二进制内容 | `DelayMessage.builder()` 后 `offer(msg)` | 就地，不新建封装 |
| 同一命名空间多个业务动作 | 同一队列，按 routing key 分流 | 就地，不新建队列 |
| 需要独立时钟、策略或消费参数 | 新 `DelayQueueOptions` 与新队列 | 新建队列，同一 clock 不新建 |
| 需要取消或改期 | 消费侧按业务状态丢弃 | 就地，不新建队列能力 |

## 坑

| 反例 | 你会看到 | 正确做法 |
|:-----|:---------|:---------|
| 以为 `createQueue()` 会声明 ready 侧 | 到期消息无交换机或无队列可路由 | 自己声明 ready 交换机、消费队列与绑定 |
| 只调 `offer(body, delay)` 又没配 `defaultRoutingKey` | `IllegalArgumentException: delay message requires a routingKey` | 显式传 routing key，或配置默认键 |
| 消费侧假设按 deadline 有序 | 重投与并发消费乱序，状态机跳步 | 校验前置状态，不依赖到达顺序 |

## 自己验

- `./gradlew :libci-workflow:compileJava :libci-webhook:compileJava`
- `grep -rn "x-febit-delay-" libci-workflow/src/main/java libci-integration-modules/webhook/src/main/java`
- `grep -rn "\.offer(" libci-workflow/src/main/java libci-integration-modules/webhook/src/main/java`
