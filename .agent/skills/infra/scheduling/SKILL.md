---
name: 周期任务调度
description: 新增或改动周期任务时读。职责是显式调度装配：TaskScheduler 生命周期、单节点 etcd 锁、幂等与限批；指定时刻触发见 delay-queue，外部编排系统不在本 skill。
---

# 周期任务调度

> 入口：`org.springframework.scheduling.TaskScheduler`　`ScheduledFuture`　`@PostConstruct`　`@PreDestroy`
> 定位：注入显式调度器装配周期任务，用 etcd 锁把多副本收敛为单执行者，测试可整体接管调度器
> 不用它：指定时刻触发一次 → [delay-queue](../delay-queue/SKILL.md)；cron 编排、任务依赖、重跑 → 外部调度系统

## 子技能

- **调度装配** — 是什么：`TaskScheduler` / `ScheduledFuture` / `HeartbeatLease` 的生命周期
  - 何时用：新增周期任务、改启动与停止、排查多副本重复执行
  - 何时不用：判断用周期还是延迟
  - 去哪看：[references/scheduling.md](references/scheduling.md)

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:-----|:---------------|
| ① | 用注入的 `TaskScheduler`，不用 `@Scheduled` | `@MockitoBean TaskScheduler` 生效后，注解任务仍执行，测试停不掉 |
| ② | `@PreDestroy` 取消 `ScheduledFuture` | `ScheduledJobIndexTest.stopCancelsThePeriodicReconcile` 失败 |
| ③ | 有写副作用的周期任务持 etcd 锁 | 多副本同时打出 `[Cleanup] Periodic scan done`，清理重复 |
| ④ | 任务体幂等且限批 | 同一 pipeline 出现两次 cleanup 删除，`queueCapacity()` 被打满 |
| ⑤ | 续租间隔小于 `ttl` | `RunnerHeartbeatLostEvent` 对存活 runner 发出 |
| ⑥ | 锁在临界区结束时释放 | 下一轮 `tryLock` 返回 false，`heldByCurrentThread()` 仍含 `LOCK_KEY` |

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:---------|:-------|:---------------------|
| 有写副作用的周期清理 | `scheduleWithFixedDelay` 加 etcd 锁 | 就地，不新建锁抽象 |
| 多个写任务共用锁配置 | 复用 `EtcdLockRegistry.create(Client)` 与 key 常量 | 新建共享配置，不为每任务新建 registry |
| 只读统计上报 | `scheduleWithFixedDelay`，不加锁，各副本各自上报 | 就地，不新建 coordinator |
| 单任务需要统一启停 | 存 `ScheduledFuture`，`destroy()` 里 cancel | 就地；多 future 协作时新建 coordinator |
| 组件内固定频率推进 | `ScheduledExecutorService.scheduleAtFixedRate` | 新建组件内 executor，业务周期任务不要自建 |
| 指定时刻或 cron 依赖 | [delay-queue](../delay-queue/SKILL.md) 或外部调度系统 | 不新建周期抽象 |

## 坑

| 反例 | 你会看到 | 正确做法 |
|:-----|:---------|:---------|
| 任务体异常直接逃出 | 调度器只记日志，业务指标与告警缺失 | 任务体内捕获并记录，保持调度存活 |
| 绕过 `HeartbeatLease` 自建 keepAlive 线程 | 与 ttl/5 节流重复续租，停止路径不统一 | 业务路径调 `HeartbeatLease.touch()` |
| 业务周期任务自建 `ScheduledExecutorService` | 测试只 mock 了 `TaskScheduler`，自建线程仍在跑 | 业务周期任务统一走 `TaskScheduler` |

## 自己验

- `grep -rn "@Scheduled" libci-workflow/src/main/java libci-integration-modules/runner-coordinator/src/main/java` 应无输出
- `grep -rn "scheduleWithFixedDelay" libci-workflow/src/main/java libci-integration-modules/runner-coordinator/src/main/java`
- `./gradlew :libci-workflow:test --tests '*PipelineCleanupServiceTest' && ./gradlew :libci-runner-coordinator:test --tests '*ScheduledJobIndexTest'`
