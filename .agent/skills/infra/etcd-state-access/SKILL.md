---
name: etcd 状态存取
description: 新增或改动 etcd 状态实体时读。职责是类型化存取：键编码、JSON 值、CAS 与同事务 side-put、对账门控；变更通知走 CDC，大对象与查询走 PostgreSQL，跨节点互斥见 etcd-lock。
---

# etcd 状态存取

> 入口：`org.febit.common.etcd.store.EtcdAccessor`　`KVCodec`　`EtcdFactory.accessor(CODEC)`
> 定位：etcd 键值包装成类型化记录，读带 modRevision，写走 CAS 或 IfAbsent，关联键同事务 side-put
> 不用它：大对象、检索、聚合 → PostgreSQL；跨节点互斥 → [etcd-lock](../etcd-lock/SKILL.md)

## 子技能

- **状态读写** — 是什么：`EtcdAccessor` / `KVRecord` / `Put` / `SidePut` / `PrefixScan`
  - 何时用：新建 Store、写 CAS、同事务写关联键、接变更通知、排查读模型残留
  - 何时不用：只判状态该不该放 etcd
  - 去哪看：[references/etcd-state-access.md](references/etcd-state-access.md)

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:-----|:---------------|
| ① | CAS 返回 `OptionalLong.empty()` 必须处理 | 并发 `cas` 返回空后无重试日志，后写覆盖先写 |
| ② | side-put 只用于同一事务的关联写 | 主键 GET 到新值，关联键 GET 仍是旧值 |
| ③ | etcd 值只放状态与轻量索引 | 值 record 出现集合或大 `byte[]` 字段，watch 事件体同步增大 |
| ④ | reconcile 删除以本次扫描 revision 门控 | `ScheduledJobQueueTest.reconcileRemoveStale_keepsLiveAndRemovesStale` 失败，新行被删 |
| ⑤ | watch 直接用事件前后值，不补 GET | observer 方法体出现 `accessor.get`，日志 revision 晚于事件 revision |
| ⑥ | 存活标记用 `putIfAbsentWithLease` 绑租约 | `HeartbeatLeaseTest.touch_createsLeaseWhenStateMissing` 失败，裸写不绑 lease |

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:---------|:-------|:---------------------|
| 新状态实体 | `Keys.Formatters` 加 `PatternFormatter`，新 Store 绑 `GenericKVCodec.ofJsonified` | 新建 formatter 与 Store，同实体改字段就地 |
| 读改写 | `KVRecord.revision()` 加 `cas` | 就地，不新建 DAO |
| 多键或关联键一起改 | `casBatch` 或 `cas(..., SidePut...)` | 就地，不新建事务层 |
| 存活标记 | `putIfAbsentWithLease` | 就地，不新建租约组件 |
| 变更通知 | 订阅 `CdcEvent` | 就地，不新建 watch 通道 |
| 需要检索、聚合、大字段 | PostgreSQL 读模型表 | 新建读模型表，单键读取就地 |

## 坑

| 反例 | 你会看到 | 正确做法 |
|:-----|:---------|:---------|
| `listWithPrefix` 前缀写错 | 不匹配键被静默跳过，返回空列表而不报错 | 先用 `listKeys` 对照键格式 |
| 把 `PrefixScan.revision()` 当记录 revision | 门控基准与单行版本混淆，误删并发写入行 | 记录用 `record.revision()`，门控用 `scan.revision()` |

## 自己验

- `./gradlew :libci-workflow:compileJava`
- `./gradlew :libci-workflow:test --tests '*HeartbeatLeaseTest' --tests '*PipelineStoreTest'`
- `grep -rn "reconcileRemoveStale" libci-integration-modules/runner-coordinator/src/main/java`
