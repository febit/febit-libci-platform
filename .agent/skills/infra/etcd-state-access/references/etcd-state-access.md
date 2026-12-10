---
name: etcd 状态存取细节
description: 新增或改动 etcd 状态实体时读：Codec、Store、CAS、side-put、watch、CDC 与 reconcile 门控。
---

# etcd 状态存取细节

## WHAT

类型化访问器 `EtcdAccessor<K,V>`，包 `org.febit.common.etcd.store`。
组成：`KVCodec` 分离键与值编码，`KVRecord` 带 modRevision，`Put` 承担三态写入，`SidePut` 承担同事务跨类型写入，`EtcdAccessor.PrefixScan` 带本次 GET revision。
配套：`GenericKVCodec.ofJsonified(PatternFormatter<K>, Class<V>)` 生成键模板加 JSON 值的 Codec，`TypedWatchObserver` 接收已解码前后值，`EtcdFactory.accessor(CODEC)` 注入 KV、watch 与 metrics。
特性：键模板与 JSON 值分离、写入带 revision 条件、watch 直接拿前后值、同事务 side-put。

## WHEN

- 适合：跨模块共享的状态真相、需要乐观锁的读改写、需要 watch 通知的状态变更
- 不适合：大对象、复杂查询、分页检索 → PostgreSQL 读模型；跨节点互斥 → [etcd-lock](../../etcd-lock/SKILL.md)

## HOW

1. 键模板统一在 `Keys.Formatters` 声明 `PatternFormatter<K>`，键格式用 `regex` 占位符声明
2. Store 只把模板绑成 `KVCodec<K,V>`，对外暴露 `find` / `putIfAbsent` / `cas`
3. 读改写：`get` 拿 `KVRecord`，基于 `value()` 算新值，用 `revision()` 调 `cas`
4. 多键或关联键：`casBatch` 或 `cas(..., SidePut...)`，全部在同一 etcd 事务提交
5. 存活标记：`putIfAbsentWithLease` 绑定 lease，进程崩溃后自动失效
6. 变更通知由 etcd-cdc 投递 MQ，业务侧订阅 `CdcEvent`，不为同一状态再自建 watch 通道
7. 读模型对账保留扫描首 GET 的 header revision，作为删行门控基准，见 `ScheduledJobScanner#page` 与 `ScheduledJobIndex#doReconcile`

### 示例

键模板，来自 `libci-workflow-contract/src/main/java/org/febit/libci/platform/workflow/contract/store/Keys.java`：

```java
            PIPELINE = PatternFormatter.builder()
                    .text(Segments.RUNNING_PIPELINES)
                    .regex("pipelineId", REGEX_NUMBER)
                    .build(PipelineStub.class);
```

Codec 与字段，来自 `libci-workflow/src/main/java/org/febit/libci/platform/workflow/store/PipelineStore.java`：

```java
    public static final KVCodec<PipelineStub, PipelineState> CODEC
            = GenericKVCodec.ofJsonified(Keys.Formatters.PIPELINE, PipelineState.class);

    private final EtcdAccessor<PipelineStub, PipelineState> accessor;
    private final KV kv;
```

Accessor 装配，来自 `libci-workflow/src/main/java/org/febit/libci/platform/workflow/store/EtcdFactory.java`：

```java
    public <K, V> EtcdAccessor<K, V> accessor(KVCodec<K, V> codec) {
        return EtcdAccessor.<K, V>builder()
                .kv(kv)
                .watch(client.getWatchClient())
                .codec(codec)
                .metrics(metrics)
                .build();
    }
```

CAS 与同事务关联写，来自 `libci-workflow/src/main/java/org/febit/libci/platform/workflow/lifecycle/PipelineLifecycle.java`：

```java
        var side = SidePut.ofCas(StageStore.CODEC, stage, stageNext, stagePrev.revision());

        var rev = store.cas(stub, pipeNext, pipe.revision(), side);
        if (rev.isEmpty()) {
            log.info("[Workflow] Pipeline cancel failed: CAS conflict pipeline={}", stub);
            return LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.casFailed(stub);
        }
```

## 参考

### API

| 类型 | 成员 | 语义 |
|:-----|:-----|:-----|
| `EtcdAccessor<K,V>` | `get(K)` | 读单键，返回带 modRevision 的 `KVRecord` |
| | `listWithPrefix(String)` / `listKeys(String)` / `countWithPrefix(String)` | 前缀读，不匹配键静默跳过 |
| | `listWithPrefixWithRevision(String)` | 前缀读加本次 GET revision |
| | `cas(K, V, long)` / `cas(K, V, long, SidePut...)` | modRevision 匹配才写，冲突返回 `OptionalLong.empty()` |
| | `casBatch(List<? extends KVRecord<K,V>>, SidePut...)` | 多键批量 CAS，整体原子 |
| | `putIfAbsent(K, V, SidePut...)` | version 0 守卫 |
| | `putIfAbsentWithLease(K, V, long, SidePut...)` | 绑 lease 的 IfAbsent |
| | `put(K, V)` / `putWithLease(K, V, long)` | 无条件覆盖 |
| | `putBatch(List<Put<K,V>>, SidePut...)` / `putBatchWithLease(...)` | 批量三态写入 |
| | `delete(K)` / `deleteWithPrefix(String)` | 删除单键或前缀 |
| | `watch(K, TypedWatchObserver)` / `watchPrefix(String, TypedWatchObserver)` | 监听，已开启 prevKV |
| | `codec()` | 取绑定 Codec，供 `SidePut.of(accessor, ...)` 使用 |
| `KVRecord<K,V>` | `key()` / `value()` / `revision()` | revision 即乐观锁令牌 |
| | `withValue(V)` / `map(Function)` / `casTo(V)` | 派生记录、映射、生成 `Put` |
| `Put<K,V>` | `of` / `ofIfAbsent` / `ofCas` | 三态写入载体，`ofCas` 可接 `KVRecord` |
| `SidePut<?,?>` | `of` / `ofIfAbsent` / `ofCas` | 同事务跨类型写，首参可传 Codec 或 Accessor |
| `EtcdAccessor.PrefixScan<K,V>` | `revision()` / `records()` | GET 的 header revision 与全部记录 |
| `TypedWatchObserver<K,V>` | `onEvent(K, V, V, EventType, long)` | 前后值已解码，另有 `onError` / `onCompleted` / `onReconnected` |

### 键与事务

- `PatternFormatter.builder().text(段).regex("id", REGEX_NUMBER).build(Stub.class)` 在 `Keys.Formatters` 定义键模板，键布局只此一处
- `GenericKVCodec.ofJsonified(Keys.Formatters.JOB, State.class)` 用模板编码键，用 JSON 编码值
- 前缀读的 `prefix` 是原始字符串，不经过 key 编码，写错前缀只会得到空列表
- `deleteWithPrefix` 删除该前缀下全部键，前缀要精确到实体段
- CAS 与 IfAbsent 是 etcd 事务条件写，重复提交因 revision 或 version 守卫失败，不会覆盖
- side-put 与主干同一事务，任一条件失败全部不写
- `put` 无条件覆盖，不校验 revision，不用于状态机转移

### 变更通知与对账

- 变更通知主通道是 etcd-cdc，watch 由部署侧承担，事件经 MQ 投递
- 业务侧订阅 `CdcEvent`，如 `ScheduledJobIndex#onEvent`
- `EtcdAccessor` 的 `watch` / `watchPrefix` 是库能力，一旦使用，`prev` 与 `next` 来自事件本身
- 事件带的 `revision` 是 modRevision，可直接用于读模型门控
- `ScheduledJobScanner#page` 从首个 `GetResponse` 取 header revision，返回 `ScheduledJobPage.revision()`
- reconcile 门控有两个条件：`etcd_revision < snapshotRev`，且 id 不在本次 scheduled 集合
- 落点是 `ScheduledJobIndex#doReconcile` → `ScheduledJobQueue.reconcileRemoveStale`

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 把 `PrefixScan` 当顶层类 import | `cannot find symbol`，它是 `EtcdAccessor` 的嵌套记录 | 用 `EtcdAccessor.PrefixScan` 限定名 | `grep -rn "import org.febit.common.etcd.store.PrefixScan" .agent libci-workflow` |
| 把 `TypedWatchObserver` 写成三参数 lambda | 编译报参数数量不匹配，接口是五参数 | 用 `onEvent(key, prev, next, eventType, revision)` | `./gradlew :libci-workflow:compileJava` |
| 在状态机分支用 `put` | 旧 revision 被无条件覆盖，冲突不返回 empty | 用 `cas` 或 `putIfAbsent` | `grep -rn "accessor.put(" libci-workflow/src/main/java` |
| 把外部传入的 pipelineId 直接构造成 `PipelineStub` 查 `PipelineStore.find` | 无报错，能读到别的 pipeline 状态 | stub 从已授权调用上下文取 | `grep -rn "new PipelineStub" libci-workflow/src/main/java libci-console/src/main/java` |
| 把 `deleteWithPrefix` 的 prefix 写成 `Keys.Segments.RUNNING_JOBS` | 无报错，删掉该段下全部 job 状态 | 前缀精确到 `Keys.Formatters.JOB` 对应段 | `grep -rn "deleteWithPrefix" libci-workflow/src/main/java` |
| 在 `JobStore` 里自造 `PatternFormatter` | 键布局散落，CDC 与清理要依赖 Store 内部常量 | 统一声明在 `Keys.Formatters`，Store 只绑 Codec | `grep -rn "PatternFormatter.builder()" libci-workflow/src/main/java` |
| 用 `putIfAbsent` 做已有状态的转移 | 冲突时静默 no-op，状态机停在当前状态 | 读 revision 后走 `cas` | `grep -rn "putIfAbsent(" libci-workflow/src/main/java` |
| 订阅 `CdcEvent` 时只看 `state`，忽略 `revision` | 旧事件覆盖新状态，读模型回退 | 用事件 `revision()` 做门控 | `grep -rn "event.revision()" libci-integration-modules/runner-coordinator/src/main/java` |
