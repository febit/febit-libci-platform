---
name: 周期任务接入细节
description: 新增或改动周期任务时读：装配骨架、生命周期、锁守护、租约续租与延迟触发边界。
---

# 周期任务接入细节

## WHAT

调度入口 `TaskScheduler` 由 Boot 自动配置，`@EnableScheduling` 在 `libci-workflow/src/main/java/org/febit/libci/platform/workflow/config/EtcdConfig.java` 上开启。
`scheduleWithFixedDelay` 返回 `ScheduledFuture`，`@PostConstruct` 启动，`@PreDestroy` 取消。
配套：`ScheduledExecutorService` 用于组件内固定频率 tick，`HeartbeatLease` 用于 etcd 存活标记续租，etcd 锁用于多副本单节点执行。
特性：显式调度器、future 可取消、有写副作用的周期体靠 etcd 锁收敛。

## WHEN

- 适合：清理、巡检、统计上报这类按间隔重复的业务任务，以及组件内必须按固定频率推进的 tick
- 不适合：指定时刻触发一次 → [delay-queue](../../delay-queue/SKILL.md)；cron 编排与跨任务依赖 → 外部调度系统

## HOW

1. 注入 `TaskScheduler`，业务类不自建线程池，测试用 `@MockitoBean` 替换它，见 `AppTestBase`
2. `@PostConstruct` 调 `scheduleWithFixedDelay`，把 `ScheduledFuture` 存字段
3. 周期体有写副作用才建 `EtcdLockRegistry`，周期体 `lockFor(常量 key)`，抢锁失败直接返回
4. 持锁后业务逻辑包在 `try/finally`，`finally` 调 `lock.close()`
5. `@PreDestroy` 先 `future.cancel(false)`，再 `registry.close()`
6. etcd 存活标记由业务路径调 `HeartbeatLease.touch()`，按 ttl/5 节流，不另起周期线程

### 示例

有写副作用的启动与停止，来自 `libci-workflow/src/main/java/org/febit/libci/platform/workflow/cleanup/PipelineCleanupCoordinator.java`：

```java
    @PostConstruct
    void init() {
        this.registry = EtcdLockRegistry.create(etcdClient);
        this.scheduledCleanup = taskScheduler.scheduleWithFixedDelay(this::periodic, props.interval());
    }

    @PreDestroy
    void destroy() {
        if (scheduledCleanup != null) {
            scheduledCleanup.cancel(false);
        }
        if (registry != null) {
            registry.close();
        }
    }
```

同文件的周期体：

```java
    private void periodic() {
        var lock = registry.lockFor(LOCK_KEY);
        if (!tryAcquire(lock)) {
            metrics.cleanup().lockSkipped();
            return;
        }
        var sample = metrics.cleanup().startTimer();
        try {
            scanAndCleanup();
        } catch (Exception e) {
            log.error("[Cleanup] Periodic cleanup failed", e);
            metrics.cleanup().error();
        } finally {
            metrics.cleanup().stopTimer(sample);
            lock.close();
        }
    }
```

只读上报不加锁，来自 `libci-integration-modules/runner-coordinator/src/main/java/org/febit/libci/platform/runner/coordinator/service/dispatch/DispatchStatsReporter.java`：

```java
    @PostConstruct
    void init() {
        this.scheduled = taskScheduler.scheduleWithFixedDelay(this::report, props.statsInterval());
        log.info("[Dispatch] Stats reporter scheduled interval={}", props.statsInterval());
    }

    @PreDestroy
    void destroy() {
        if (scheduled != null) {
            scheduled.cancel(false);
        }
    }
```

组件内固定频率 tick，来自 `libci-console/src/main/java/org/febit/libci/platform/console/realtime/trace/JobTraceService.java`：

```java
        ticker.scheduleAtFixedRate(
                this::heartbeatTick, HEARTBEAT_INTERVAL_SECONDS, HEARTBEAT_INTERVAL_SECONDS, TimeUnit.SECONDS
        );
        ticker.scheduleAtFixedRate(
                this::sliceTick, props.sliceIntervalMillis(), props.sliceIntervalMillis(), TimeUnit.MILLISECONDS
        );
```

## 参考

### 调度器选型

| 机制 | 适用 | 生命周期 |
|:-----|:-----|:---------|
| `TaskScheduler.scheduleWithFixedDelay` | 业务周期任务，上一轮结束后再计时 | `@PostConstruct` 启动，`@PreDestroy` cancel |
| `TaskScheduler.scheduleAtFixedRate` | 必须按固定频率触发且单轮耗时稳定 | `@PostConstruct` 启动，`@PreDestroy` cancel |
| `ScheduledExecutorService` | 组件内部 tick，如 SSE 心跳、切片排空 | 组件 `start` 启动，`stop` 关闭 |
| `HeartbeatLease.touch` | etcd 存活标记续租 | 业务路径触发，`CaffeineThrottle` 按 ttl/5 节流 |
| `RabbitDelayQueue` | 指定时刻触发一次 | `close()` 停机 |

### 锁与租约

- 有写副作用的周期体拿锁，抢锁失败计 `lockSkipped` 并返回，不进入业务扫描
- `tryAcquire` 捕获 `InterruptedException` 后恢复中断标志，再返回 false
- `HeartbeatLease` 由 `EtcdFactory.heartbeatLease` 装配，window 是 ttl 除以 5
- `touch` 走 `CaffeineThrottle`，`stop` 先 reset 再 revoke lease 并 delete state
- 只读上报不加锁，各副本打各自节点投影

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 把 `scheduleWithFixedDelay` 返回值赋给 `Thread` | `cannot find symbol`，返回类型是 `ScheduledFuture` | 存进 `ScheduledFuture` 字段 | `./gradlew :libci-workflow:compileJava` |
| 给 `scheduleWithFixedDelay` 传 `Instant` 作间隔 | 编译报类型不兼容，方法收 `Duration` 或 long 加 `TimeUnit` | 传 `props.interval()` | `grep -rn "scheduleWithFixedDelay" libci-workflow/src/main/java` |
| 只读上报也加锁 | 抢不到锁的副本静默丢掉本节点视图，白耗租约 | 只读周期体不加锁 | `grep -n "lockFor" libci-integration-modules/runner-coordinator/src/main/java/org/febit/libci/platform/runner/coordinator/service/dispatch/DispatchStatsReporter.java` |
| 把 `HeartbeatLease.stop(stub)` 的 stub 从请求参数构造 | 无报错，调用方可撤销别的 job 心跳 | stub 从本机任务路径或 CDC 事件取 | `grep -rn "\.stop(" libci-workflow/src/main/java/org/febit/libci/platform/workflow/store` |
| 吞掉 `InterruptedException` | 中断标志丢失，停机信号失效 | 调 `Thread.currentThread().interrupt()` | `grep -n -A5 "catch (InterruptedException e)" libci-workflow/src/main/java/org/febit/libci/platform/workflow/cleanup/PipelineCleanupCoordinator.java` |
| 在 `periodic()` 里调 `registry.close()` 当取消调度 | close 是空实现，future 仍继续触发 | 调 `scheduledCleanup.cancel(false)` | `grep -n "scheduledCleanup.cancel" libci-workflow/src/main/java/org/febit/libci/platform/workflow/cleanup/PipelineCleanupCoordinator.java` |
| 长任务用 `scheduleAtFixedRate` | 多轮重叠，线程池被占满 | 用 `scheduleWithFixedDelay` | `grep -rn "scheduleAtFixedRate" libci-console/src/main/java` |
| 用周期任务做精确时刻触发 | 轮询粒度决定误差，空转也占锁 | 指定时刻走 `RabbitDelayQueue` | `grep -rn "scheduleWithFixedDelay" libci-integration-modules/runner-coordinator/src/main/java` |
