---
name: 稳定性
description: 稳定性：依赖挂了的影响、容量估算与扩容信号。
---

# 稳定性

[← 返回运维索引](README.md)

## 依赖

挂了的影响如下；观测见 [observability 的中间件](observability.md#中间件)，处置见 [runbook 的依赖不可用](runbook.md#依赖不可用)。

| 依赖          | 挂了影响                     | 慢 / 抖动时                 |
|---------------|------------------------------|-----------------------------|
| etcd          | 流水线状态停摆，守护纠错失据 | CAS 冲突增多、状态推进变慢  |
| PostgreSQL    | 读模型不可读，写路径失败     | 读模型滞后、接口 P95 上升   |
| RabbitMQ      | 事件投递中断，状态不推进     | 读模型更新滞后、事件积压    |
| Redis         | 权限缓存退化、令牌用量统计停 | 缓存 miss 增多、命中率下降  |
| 外部 Git 服务 | 仓库同步、推送触发不可用     | 同步超时、推送延迟          |
| Runner        | 作业无人执行                 | 领取变慢、`queue.time` 上升 |

## 容量

**采集**

```bash
ROOT='【存储根目录】'
du -sh "$ROOT/jobs-trace" "$ROOT/jobs-artifacts"
```

```sql
SELECT count(*) AS pipelines
FROM workflow.pipeline
WHERE created_at >= now() - INTERVAL '1 day';

SELECT relname, pg_size_pretty(pg_total_relation_size(c.oid)) AS SIZE
FROM pg_class C JOIN pg_namespace n
ON n.oid = C.relnamespace
WHERE n.nspname IN ('workflow', 'log', 'git') AND C.relkind = 'r'
ORDER BY pg_total_relation_size(C.oid) DESC LIMIT 10;
```

**估算**

| 量         | 算法                                                                  |
|------------|-----------------------------------------------------------------------|
| 日志日增   | 日流水线数 × 每流水线日志体积（同时取 P50 与 P95）                    |
| 产物日增   | 日作业数 × 产物命中率 × 平均产物体积                                  |
| 存储总量   | 日增 × 保留天数 × 1.5（副本与临时文件）                               |
| 数据库增长 | 日流水线数 × 每流水线行数（流水线 + 阶段 + 作业 + attempt）× 平均行宽 |

**扩容信号**

| 信号                                                            | 指向                  |
|-----------------------------------------------------------------|-----------------------|
| `lifecycle_job_queue_time_seconds_bucket` P95 上升              | Runner 不足或调度受阻 |
| `guard_delay_armed_total` 与 `guard_delay_fired_total` 间距拉大 | workflow 实例不足     |
| `http_server_requests_seconds_bucket` P95 上升且依赖正常        | console 实例不足      |
| 存储余量低于扩容阈值（见参考值）                                | 磁盘占用增长          |
| `guard_holdouts_total_keys` 快增                                | 备份区键数增长        |

**参考值**

| 项                     | 值             |
|------------------------|----------------|
| console 单实例承载     | 【部署方填写】 |
| integration 单实例承载 | 【部署方填写】 |
| workflow 单实例承载    | 【部署方填写】 |
| 存储扩容阈值           | 【部署方填写】 |

**中间件自身容量**（不只是应用存储根目录）

| 对象       | 容量信号                                                               |
|------------|------------------------------------------------------------------------|
| etcd       | 数据库 quota 接近上限（`etcdctl endpoint status` 的 dbSize）           |
| PostgreSQL | 表增长与磁盘占用，见 [reference 的日志表归档](reference.md#日志表归档) |

## 自动清理与保留

终态流水线的 `running/**` 由 workflow 定期转存 `holdouts/**` 后删除；对账 / 删除失败按阈值转兜底。清理间隔、保留窗口与失败阈值由 `app.guard.*`（`app.guard.delay.cleanup-hold`、`cleanup-hold-non-success`、`app.guard.cleanup.*`）控制，以部署配置为准。

- `running/**` 在保留窗口内存在属预期行为。
- 作业日志与产物没有自动回收；`max-bytes` 是写入上限，不是保留期。
- 日志表按月分区、按 UUIDv7 `id` 分区，依赖 `pg_partman` 后台任务预加载（见 [reference 的日志表归档](reference.md#日志表归档)）。

## 过载自保

- 应用侧：有界读取、有界队列、明确超时
- 网关侧：体积上限，见 [playbook 的接口分级与限额评估](playbook.md#接口分级与限额评估)
- 应用侧内存上界：代码常量
