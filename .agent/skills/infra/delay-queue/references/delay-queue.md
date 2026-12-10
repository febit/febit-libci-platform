---
name: 延迟队列接入细节
description: 接入或排查延迟队列时读：offer 选型、ready 绑定、重投拓扑、可靠性边界与反例。
---

# 延迟队列接入细节

## WHAT

接口 `org.febit.common.rabbit.delay.RabbitDelayQueue`，由 `DelayQueueOptions.createQueue()` 创建。
组成：`DelayMessage` 消息、`DelayReceipt` 回执、`DelayPolicy` 重投策略、`DelayQueueTopology` 拓扑命名、`DelayQueueMetrics` 指标、`DelayQueuePublishException` 发布异常。
特性：wait 队列按 TTL 到期进 rehop，重投逼近 deadline，publisher confirm，manual ack，不依赖 `x-delayed-message` 插件，不读配置文件，不依赖 Spring 容器。

## WHEN

- 适合：指定时刻触发一次动作，允许秒级窗口，重复由消费侧吸收
- 不适合：周期轮询 → [scheduling](../../scheduling/SKILL.md)；取消、改期、严格保序、内容改写 → 业务状态机或数据库轮询；大范围扫描 → 业务表驱动

## HOW

1. 构建 `DelayQueueOptions`，`name` 与 `connectionFactory` 必填，其余按需
2. 调 `createQueue()` 声明 wait / rehop / dlx 拓扑，启动内部重投消费者
3. 确认 ready 交换机存在，声明消费队列并按 routing key 绑定
4. 按 [SKILL.md](../SKILL.md) 决策表选 `offer` / `offerAt` / `offer(DelayMessage)`
5. 监听 ready 队列，业务处理完成后 ack，重复由幂等守卫吸收
6. 停机调 `close()` 停接收并释放连接

### 示例

队列装配，来自 `libci-workflow/src/main/java/org/febit/libci/platform/workflow/config/rabbit/DelayConfig.java`：

```java
    @Bean(name = DELAY_QUEUE_BEAN_NAME)
    public RabbitDelayQueue rabbitDelayQueue(ConnectionFactory connectionFactory) {
        var options = DelayQueueOptions.builder()
                .name(props.name())
                .connectionFactory(connectionFactory)
                .readyExchange(props.readyExchange())
                .metrics(new DelayQueueMetricsImpl(metrics.delay()))
                .build();
        return options.createQueue();
    }
```

ready 队列绑定，来自 `libci-workflow/src/main/java/org/febit/libci/platform/workflow/config/rabbit/DelayedJobRabbitConfig.java`：

```java
    @Bean
    public Declarables delayedJobTopology(
            @Qualifier(DelayConfig.READY_EXCHANGE_NAME)
            TopicExchange readyExchange,
            LifecycleAdvanceProps props
    ) {
        var queue = QueueBuilder.durable(props.delayQueue().job()).build();
        var binding = BindingBuilder.bind(queue)
                .to(readyExchange)
                .with(LifecycleConst.RoutingKeys.DELAYED_JOB);
        log.info(
                "[Delayed] Queue declared queue={} readyExchange={} routingKey={}",
                queue.getName(), readyExchange.getName(), LifecycleConst.RoutingKeys.DELAYED_JOB
        );
        return new Declarables(List.of(queue, binding));
    }
```

绝对时刻投递，来自 `libci-workflow/src/main/java/org/febit/libci/platform/workflow/lifecycle/JobLifecycle.java`：

```java
            delayQueue.offer(DelayMessage.builder()
                    .routingKey(LifecycleConst.RoutingKeys.DELAYED_JOB)
                    .jsonContent(JacksonUtils.jsonify(attempt))
                    .deadline(until)
                    .build()
            );
```

## 参考

### API

| 类型 | 成员 | 语义 |
|:-----|:-----|:-----|
| `RabbitDelayQueue` | `readyExchange()` / `connectionFactory()` | 到期投递交换机名与创建它的连接工厂 |
| | `offer(DelayMessage)` | 投递，失败抛 `DelayQueuePublishException` |
| | `offer(String, String, Duration)` | 相对延迟，构建时取当前时刻 |
| | `offerAt(String, Map, String, Instant)` | 绝对时刻 |
| | `offer(String, Duration)` / `offerAt(Map, String, Instant)` | 用默认 routing key，未配置时抛 `IllegalArgumentException` |
| | `close()` | 停内部消费者并释放连接 |
| `DelayMessage.Builder` | `deadline(Instant)` / `delay(Duration)` | `delay` 立即换算成 deadline，二者取一 |
| | `routingKey(String)` / `header(String, Object)` / `headers(Map)` | routing key 与用户 header |
| | `content(byte[])` / `content(String)` / `jsonContent(String)` | 负载与 contentType |
| `DelayReceipt` | `id()` / `routingKey()` / `deadline()` / `delay()` | 投递回执，id 可辅助业务判重 |
| `DelayQueueOptions.Builder` | `name` / `connectionFactory` | 必填，name 是拓扑命名空间 |
| | `readyExchange` / `defaultRoutingKey` | 覆盖默认 ready ex 与默认 routing key |
| | `clock` / `policy` / `consumer` / `confirmTimeout` / `metrics` / `idGenerator` | 可选，均有默认值 |
| `DelayPolicy` | `delay(DelayContext ctx)` | 返回下一跳等待时长，小于等于 0 表示立即投递 |
| `DelayQueueMetrics` | `onOffer` / `onRehop` / `onPublishReady` / `onDeadLetter` | 指标接口，默认丢弃 |

### 策略与误差

- `DelayPolicy` 实现须线程安全，内部重投监听器多线程共享同一实例
- 默认策略 `FixedRoundingDelayPolicy.ofRounding(1.0)` 总是向上取整到整秒，取 0 则截断到整秒
- 触发时刻落在 deadline 到 deadline 加 1s 窗口内，窗口由策略决定，外部不暴露 tolerance
- wait 队列按 TTL 分档，每档固定优先级，档位定义在 `Dispatcher`
- 档位为 1s→19 / 2s→18 / 5s→17 / 15s→16 / 30s→15 / 1m→14 / 2m→13 / 5m→12 / 15m→11 / 30m→10 / 1h→9 / 3h→8 / 6h→7 / 12h→6
- 改档位即改变重投梯度与优先级，替换策略即替换整套逼近行为，重投框架不变
- 升级保持 `name` 不变，拓扑名与在途消息 deadline 稳定；改档位后旧消息按新档位解析，脏数据需换新命名空间

### 可靠性

| 维度 | 措施 |
|:-----|:-----|
| 持久化 | wait 与 rehop 队列 durable，消息 deliveryMode=2 |
| 投递确认 | 每次发布独立信道 confirmSelect 后等 confirm，ready 发布 mandatory=true |
| at-least-once | 重投消费者 manual ack，发布确认成功后才 ack，崩溃只会重复 |
| 坏消息 | 控制头解析失败时 nack，不重入队，进 rehop DLX，DLX 无消费者 |
| 重投失控 | 不设硬跳数上限，跳数仅记录，策略可读跳数自行提前交付 |
| 队头阻塞 | wait 队列每条消息设 TTL 与优先级，tier 越短优先级越高 |
| 停机 | `close()` 停内部消费者，未 ack 消息重启后重投 |
| 未路由兜底 | ready 发布开 mandatory=true，未路由消息退回发布方，需要不丢时配 alternate-exchange |
| 时钟 | 重投判定用配置的 `Clock`，默认系统 UTC，多副本需 NTP 同步 |

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 把 `DelayQueueOptions` 当 `RabbitDelayQueue` 调 `offer` | `cannot find symbol`，options 只有 `createQueue()` | 先 `createQueue()` 再投递 | `./gradlew :libci-workflow:compileJava` |
| 把 `Duration` 传给 `DelayMessage.Builder.deadline` | 编译报类型不兼容，deadline 收 `Instant` | 传 `Instant`，或用 `delay(Duration)` | `grep -rn "\.deadline(" libci-workflow/src/main/java` |
| 连续调 `delay(Duration)` 当累计时长 | 每次调用覆盖 deadline，触发整体后移 | 只设一次 deadline | `grep -rn "\.delay(" libci-workflow/src/main/java` |
| 把外部传入 routingKey 直接给 `offerAt` | 无报错，消息可被路由到任意 ready 队列 | routing key 取 `LifecycleConst.RoutingKeys` 常量 | `grep -rn "\.offerAt(" libci-workflow/src/main/java` |
| 多副本未做 NTP 同步 | deadline 有偏移，提前或延后触发 | 统一时钟源 | `timedatectl status` |
| 在 `DelayPolicy.delay` 里做业务扫描 | 策略只返回等待时长，扫描会在每次重投放大 | 扫描走业务周期任务 | `grep -rn "implements DelayPolicy" libci-workflow/src/main/java` |
| 用户 header 放自定义 POJO | `IllegalArgumentException: unsupported header value type` | 只放 AMQP 可编码类型，复杂结构放 body | `grep -rn "\.header(" libci-workflow/src/main/java` |
