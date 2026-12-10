---
name: etcd 分布式锁细节
description: 接入 etcd 锁或处理锁丢失时读：API、重入与多键语义、恢复风格、配置项与反例。
---

# etcd 分布式锁细节

## WHAT

接口 `EtcdLock` 与类 `EtcdLockRegistry`，包 `org.febit.common.etcd.locks`。
组成：`EtcdLockRegistry` 按线程持有租约与锁状态，`EtcdLock` 是单次获取句柄，`EtcdLockOptions` 管 ttl 与等待策略，`EtcdLockCredential` 暴露 leaseId 与 fencing token。
配套：`EtcdLockLostException` 给出 `reason()`，`EtcdLockLostReason` 给出丢失原因分类。
特性：按 key 重入、多键顺序获取、租约自动过期、锁丢失检测、fencing token 取自 grantedKey 的 createRevision。

## WHEN

- 适合：多副本只允许一个节点执行的临界区
  - 进程崩溃后靠租约自动释放
- 不适合：单进程互斥 → `ReentrantLock`；状态读改写 → [etcd-state-access](../../etcd-state-access/SKILL.md) 的 CAS；长事务业务锁 → 数据库行锁

## HOW

1. 按使用方建 `EtcdLockRegistry` 并复用
   - `@PostConstruct` 创建，`@PreDestroy` 调 `close()` 收尾
   - 同一 key 不跨 registry
2. 用 `lockFor(key)` 取句柄，多资源用 `lockFor(k1, k2)`，所有调用点保持相同键序
3. 先 `tryLock(Duration)`，确需排队才换 `lock()`，见 [SKILL.md](../SKILL.md) 决策表
4. 临界区结束在 `finally` 调 `lock.close()`
5. 锁丢失的恢复风格
   - 临界区末尾 `isLockLost()`，补偿后 `acknowledgeLoss()`，再让 `close()` 抑制丢失异常
   - 或让 `EtcdLockLostException` 从 `@Transactional` 方法逃出触发回滚，业务自定义异常则先补偿再抛

### 示例

启动与停止，来自 `libci-workflow/src/main/java/org/febit/libci/platform/workflow/cleanup/PipelineCleanupCoordinator.java`：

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

周期体退出路径，来自同文件：

```java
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

抢锁入口，来自同文件：

```java
    private boolean tryAcquire(EtcdLock lock) {
        try {
            if (lock.tryLock(props.tryLockTimeout())) {
                metrics.cleanup().lockAcquired();
                return true;
            }
            log.debug("[Cleanup] Cleanup lock not acquired, another node cleaning");
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("[Cleanup] Cleanup lock acquire interrupted", e);
            return false;
        }
    }
```

## 参考

### API

| 类型 | 成员 | 语义 |
|:-----|:-----|:-----|
| `EtcdLockRegistry` | `create(Client)` / `create(Client, EtcdLockOptions)` | 创建 registry |
| | `builder().client(c).ttl(...).tryLockTimeout(...).waitMax(...).strict(...).build()` | 编程式构建 |
| | `lockFor(String)` / `lockFor(String...)` / `lockFor(List<String>)` / `lockFor(ByteSequence)` | 取句柄，多键按顺序获取 |
| | `lockForBytes(List<ByteSequence>)` | 已编码键入口，跳过字符串归一化 |
| | `heldByCurrentThread()` / `isHeldByCurrentThread(List<ByteSequence>)` | 当前线程持有快照与持有判定 |
| | `close()` | 空实现，不释放已持有锁 |
| `EtcdLock` | `tryLock(Duration)` | 限时竞争，重入返回 true 并增加引用计数 |
| | `tryLock()` | 用 `tryLockTimeout` 作等待上限 |
| | `lock()` / `lockInterruptibly()` | 用 `waitMax` 作等待上限，`lock()` 把中断转成 `EtcdLockException` |
| | `isAcquired()` / `isUnlocked()` | 本地是否已获取或已释放 |
| | `isLockLost()` | 未持有返回 false，逐键 GET 锁键判丢失 |
| | `acknowledgeLoss()` | 抑制后续释放时的 `EtcdLockLostException`，单向 |
| | `close()` | 已获取且未释放时调 `unlock()` |
| `EtcdLockOptions` | `defaults()` / `builder()` | 取默认选项或编程式构建 |
| `EtcdLockLostException` | `reason()` / `credential()` | 丢失根因与持有快照 |
| `EtcdLockCredential` | `leaseId()` / `key()` / `grantedKey()` / `fencingToken()` | 持有快照，fencing token 是 grantedKey 的 createRevision |

### 重入与多键

- 同一 registry、同一线程、同一 key 再获取：引用计数加一，每次 `unlock()` 或 `close()` 减一，归零才释放远程锁
- 重入范围是单个 registry 实例，跨 registry 是两份独立远程持有
- 同一 `EtcdLock` 实例二次 `tryLock` 抛 `IllegalStateException`，要重入须重新 `lockFor`
- 多键按顺序获取，失败回滚已获取的键，不是单个事务，所有节点用相同键序

### 配置项

| 选项 | 默认 | 作用 |
|:-----|:-----|:-----|
| `ttl` | 5s | 租约时长，keep-alive 在续 |
| `tryLockTimeout` | 2s | 无参 `tryLock()` 的等待上限 |
| `waitMax` | -1s | `lock()` 的等待上限，-1 表示无限 |
| `strict` | false | 冗余 `unlock()` 抛 `IllegalStateException`，否则只记 debug |

### 崩溃安全与事务

- 进程崩溃或网络断时 keep-alive 流终止，租约在 ttl 后过期
- 本地判定丢失要等 keep-alive 终止满 1.5 倍 ttl，临界区长度本身不触发丢失
- `isLockLost()` 的逐键 GET 是远程调用，放在临界区之后，不按固定间隔轮询
- `close()` 对已释放实例无副作用，未获取成功时调用也安全
- `EtcdLockLostException` 逃出 `@Transactional` 方法时 Spring 回滚；自有业务异常先补偿再抛

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 把 `EtcdLockRegistry` 当 `EtcdLock` 调 `tryLock(Duration)` | `cannot find symbol`，registry 只生产句柄 | 先 `lockFor` 再尝试获取 | `./gradlew :libci-workflow:compileJava` |
| 把 `lock.tryLock(props.tryLockTimeout())` 结果赋给 `Duration` | 布尔值赋给时长，编译报类型不兼容 | 用 `boolean acquired` 接返回值 | `grep -rn "tryLock(" libci-workflow/src/main/java` |
| 用 `isAcquired()` 代替 `isLockLost()` 做末尾检测 | 本地 acquired 仍为 true，丢失时不会补偿 | 末尾调 `isLockLost()` | `grep -rn "isAcquired()" libci-workflow/src/main/java` |
| 把 `PipelineCleanupCoordinator.LOCK_KEY` 换成外部传入的 pipelineId | 无报错，调用方可借同名锁阻塞别的清理任务 | key 取类内常量 | `grep -n "LOCK_KEY" libci-workflow/src/main/java/org/febit/libci/platform/workflow/cleanup/PipelineCleanupCoordinator.java` |
| 在 `tryAcquire` 的 catch 里不恢复中断标志 | 停机信号丢失，线程继续下一轮调度 | 调 `Thread.currentThread().interrupt()` 后 return false | `grep -n -A5 "catch (InterruptedException e)" libci-workflow/src/main/java/org/febit/libci/platform/workflow/cleanup/PipelineCleanupCoordinator.java` |
| 在 `EtcdLockRegistry#close` 里写释放锁逻辑 | registry 关闭是空实现，远程锁仍被持有 | 释放放 `lock.close()` | `grep -rn "lock.close()" libci-workflow/src/main/java` |
| 临界区开始前调 `isLockLost()` | 未持有时返回 false，检测等于没做 | 放到临界区末尾 | `grep -rn "isLockLost()" libci-workflow/src/main/java` |
| 把临界区超过 ttl 当成锁丢失 | keep-alive 会续租，业务被误回滚 | 读 `EtcdLockLostReason` 判定根因 | `grep -rn "EtcdLockLostReason" libci-workflow/src/main/java` |
