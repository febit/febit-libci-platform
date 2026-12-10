---
name: etcd 分布式锁
description: 给跨节点临界区加锁时读。覆盖 EtcdLockRegistry 与 EtcdLock 的加锁协议、配置项、锁丢失恢复；单进程互斥用 JDK 锁，状态读改写用 etcd-state-access。
---

# etcd 分布式锁

> 入口：`org.febit.common.etcd.locks.EtcdLockRegistry`　`EtcdLock`　`EtcdLockOptions`
> 定位：etcd 租约互斥，崩溃后租约到期释放，省掉自建过期键与心跳
> 不用它：单进程互斥 → `ReentrantLock` / `synchronized`；状态读改写 → [etcd-state-access](../etcd-state-access/SKILL.md) 的 CAS

## 子技能

- **锁协议** — 是什么：`EtcdLockRegistry` / `EtcdLock` / `EtcdLockOptions`
  - 何时用：首次接入、重入与多键、锁丢失恢复
  - 何时不用：只判该不该加锁
  - 去哪看：[references/etcd-lock.md](references/etcd-lock.md)

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:-----|:---------------|
| ① | `tryLock` 成功后每个退出路径都关句柄 | 持锁方不走 `close()`，其他节点 `tryLock(timeout)` 返回 false 直到租约过期 |
| ② | `tryLock` 返回 false 走跳过分支 | 竞争被记成 `[Cleanup] Periodic cleanup failed`，`lockSkipped` 指标不增 |
| ③ | 锁丢失走补偿或显式逃逸 | 栈里出现 `Suppressed: org.febit.common.etcd.locks.EtcdLockLostException` |
| ④ | 同一 `EtcdLock` 句柄只获取一次 | `IllegalStateException: lock has already been acquired` |
| ⑤ | `acknowledgeLoss()` 在补偿完成后调用 | 业务已提交但无回滚日志，丢失被标记为已确认 |
| ⑥ | 同 key 只用同一 registry | `heldByCurrentThread()` 对同 key 返回两份 credential，两个线程互等 |

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:---------|:-------|:---------------------|
| 周期任务抢主 | `registry.lockFor(LOCK_KEY)` 加 `tryLock(timeout)` | 就地，不新建锁封装 |
| 多个周期任务共用配置 | 复用 `EtcdLockRegistry.create(Client)` | 新建共享 registry，不为每任务新建 options 类 |
| 单次一次性任务 | 直接 `lockFor(key)` | 就地，不新建 registry |
| 多资源同时持有 | `lockFor(k1, k2)`，失败回滚已获取键 | 就地，不新建多键锁类型 |
| 每个资源独立并发域 | 按资源派生 key | 新建 key 常量，不复用全局 `LOCK_KEY` |
| 临界区可能长于 ttl | keep-alive 续租，末尾 `isLockLost()` | 拆段就地，不新建心跳线程 |

## 坑

| 反例 | 你会看到 | 正确做法 |
|:-----|:---------|:---------|
| `try-with-resources` 包整个临界区 | 业务异常与锁丢失同时抛出时，丢失进 suppressed | 末尾 `isLockLost()` 补偿，或显式捕获丢失异常 |
| 多键在不同节点用不同顺序 | 交叉等待，两个节点都停在 `tryLock(timeout)` | 所有调用点固定 `lockFor` 参数顺序 |

## 自己验

- `./gradlew :libci-workflow:compileJava :libci-runner-coordinator:compileJava`
- `grep -rn "lockFor(" libci-workflow/src/main/java libci-integration-modules/runner-coordinator/src/main/java`
- `grep -rn "registry.close()" libci-workflow/src/main/java libci-integration-modules/runner-coordinator/src/main/java`
